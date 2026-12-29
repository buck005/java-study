package com.javastudy.stage06.jdbc;

import com.javastudy.stage06.miniorm.entity.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * 【本节目标】
 * 用最原始的 JDBC 完成一次完整 CRUD：拿到连接、预编译 SQL、执行、映射结果集、关闭资源。
 *
 * 【阅读顺序】
 * run（整体流程）-> insert（自增主键回填）-> findById（ResultSet 映射）
 * -> findByCity（多行结果）-> update -> batchInsert（批量）-> cleanup（清理演示数据）
 *
 * 【观察点】
 * - 所有资源都用 try-with-resources，关闭顺序是「后声明的先关」：ResultSet -> PreparedStatement -> Connection。
 * - SQL 一律用 ? 占位；表名 `user` 用反引号，避免和系统表混淆。
 * - 演示数据统一用 demo_jdbc_ 前缀，结束时物理删除，保证脚本可以反复跑。
 * - 如果数据库里还没有建表，这里会捕获 SQLException 并打印引导信息，而不是直接崩掉。
 *
 * 与前端 ORM 的对照：
 * - Prisma 的 `prisma.user.findUnique({where:{id}})` 最终也会翻译成这条带 ? 的 SQL；
 * - TypeORM 的 repository.findById 同理。ORM 只是把这里的重复劳动藏起来了。
 */
public class JdbcCrudDemo {

    /** 演示数据前缀：便于最后清理，不污染 data.sql 里的模拟数据 */
    private static final String DEMO_PREFIX = "demo_jdbc_";

    public static void run() {
        System.out.println("  连接配置：" + DbConfig.describe());
        try (Connection conn = DbConfig.getConnection()) {
            System.out.println("  连接成功，数据库版本：" + conn.getMetaData().getDatabaseProductVersion());
            cleanup(conn);

            System.out.println();
            System.out.println("  1) 新增：INSERT + 自增主键回填");
            long id = insert(conn, DEMO_PREFIX + System.currentTimeMillis(), "张三", "杭州");
            System.out.println("  新增成功，数据库生成的 id = " + id);

            System.out.println();
            System.out.println("  2) 按主键查询：SELECT ... WHERE id = ?");
            findById(conn, id).ifPresentOrElse(
                    user -> System.out.println("  查到：" + user),
                    () -> System.out.println("  没查到"));
            System.out.println("  查一个不存在的 id：");
            System.out.println("  结果：" + findById(conn, 999999L));

            System.out.println();
            System.out.println("  3) 条件查询 + 多行映射");
            List<User> users = findByCity(conn, "杭州");
            System.out.println("  杭州的用户共 " + users.size() + " 条（只取最新 5 条）：");
            users.forEach(user -> System.out.println("    " + user));

            System.out.println();
            System.out.println("  4) 更新：UPDATE ... WHERE id = ?");
            int affected = updateCity(conn, id, "宁波");
            System.out.println("  executeUpdate 返回受影响行数 = " + affected);
            findById(conn, id).ifPresent(user -> System.out.println("  更新后再查：" + user));

            System.out.println();
            System.out.println("  5) 批量插入：addBatch + executeBatch");
            int[] batchResult = batchInsert(conn, "批量用户");
            System.out.println("  每个语句的受影响行数：" + arrayToString(batchResult));

            System.out.println();
            System.out.println("  6) 清理演示数据（物理删除以 demo_jdbc_ 开头的用户）");
            int deleted = cleanup(conn);
            System.out.println("  清理了 " + deleted + " 行");
            System.out.println();
            System.out.println("  JDBC 的固定套路：Connection -> PreparedStatement -> ResultSet -> 映射 -> 关闭。");
            System.out.println("  真实项目里这套模板被 MyBatis / Hibernate 封装，连接由 HikariCP 池化，");
            System.out.println("  但「连接从哪来、SQL 怎么执行、结果怎么映射、资源谁关闭」这四件事永远不变。");
        } catch (SQLException e) {
            printSqlException(e);
        }
    }

    /**
     * 新增一条用户，返回数据库生成的主键。
     *
     * 为什么传 Statement.RETURN_GENERATED_KEYS：
     * 自增主键由数据库生成，不告诉驱动「我要主键」，executeUpdate 之后就拿不到它，
     * 后续「按 id 查刚插入的数据」就无从下手。MyBatis 的 useGeneratedKeys 就是打开这个开关。
     */
    private static long insert(Connection conn, String username, String nickname, String city) throws SQLException {
        String sql = "INSERT INTO `user` (username, password_hash, nickname, email, city, status) VALUES (?, ?, ?, ?, ?, ?)";
        System.out.println("  SQL：" + sql);
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, "$2a$10$demoHashPlaceholder");
            ps.setString(3, nickname);
            ps.setString(4, username + "@example.com");
            ps.setString(5, city);
            ps.setInt(6, 1);
            int rows = ps.executeUpdate();
            System.out.println("  executeUpdate 返回 = " + rows);
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new SQLException("插入成功但没有返回自增主键，请检查表定义");
            }
        }
    }

    /** 按主键查询单条，返回 Optional 表示「可能查不到」 */
    private static java.util.Optional<User> findById(Connection conn, long id) throws SQLException {
        String sql = "SELECT id, username, nickname, email, city, status FROM `user` WHERE id = ? AND deleted = 0";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return java.util.Optional.of(mapUser(rs));
                }
                return java.util.Optional.empty();
            }
        }
    }

    private static List<User> findByCity(Connection conn, String city) throws SQLException {
        String sql = "SELECT id, username, nickname, email, city, status FROM `user` "
                + "WHERE city = ? AND deleted = 0 ORDER BY id DESC LIMIT 5";
        List<User> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, city);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapUser(rs));
                }
            }
        }
        return result;
    }

    private static int updateCity(Connection conn, long id, String city) throws SQLException {
        String sql = "UPDATE `user` SET city = ?, updated_at = NOW() WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, city);
            ps.setLong(2, id);
            return ps.executeUpdate();
        }
    }

    /**
     * 批量插入。
     *
     * 为什么不循环执行 executeUpdate：每条 SQL 都走一次网络往返，1000 条就是 1000 次；
     * addBatch 把语句攒起来一次发送，驱动还能改写成一个多值 INSERT，性能差几倍到几十倍。
     * 注意：批量操作要放在事务里（或依赖驱动的 rewriteBatchedStatements），否则每条仍是独立提交。
     */
    private static int[] batchInsert(Connection conn, String nicknamePrefix) throws SQLException {
        String sql = "INSERT INTO `user` (username, password_hash, nickname, city, status) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 1; i <= 3; i++) {
                ps.setString(1, DEMO_PREFIX + "batch_" + i + "_" + System.currentTimeMillis());
                ps.setString(2, "$2a$10$demoHashPlaceholder");
                ps.setString(3, nicknamePrefix + i);
                ps.setString(4, i % 2 == 0 ? "上海" : "杭州");
                ps.setInt(5, 1);
                ps.addBatch();
            }
            return ps.executeBatch();
        }
    }

    /** 清理本次演示插入的数据；真实项目里数据不删，这里只是为了让脚本可以重复执行 */
    private static int cleanup(Connection conn) throws SQLException {
        String sql = "DELETE FROM `user` WHERE username LIKE ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, DEMO_PREFIX + "%");
            return ps.executeUpdate();
        }
    }

    /**
     * ResultSet -> 实体的手工映射。
     * 按「列名」取值而不是按下标：下标一旦调整 SQL 的列顺序就会错位，列名更稳。
     */
    private static User mapUser(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setNickname(rs.getString("nickname"));
        user.setEmail(rs.getString("email"));
        user.setCity(rs.getString("city"));
        user.setStatus(rs.getInt("status"));
        return user;
    }

    private static String arrayToString(int[] values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(values[i]);
        }
        return sb.append(']').toString();
    }

    /** 统一的失败提示：区分「连不上」和「表不存在」两种情况，给出可执行的下一步 */
    static void printSqlException(SQLException e) {
        System.out.println("  JDBC 操作失败，已跳过（不影响学习流程）");
        System.out.println("    SQLState = " + e.getSQLState() + ", errorCode = " + e.getErrorCode());
        System.out.println("    消息 = " + e.getMessage());
        String message = e.getMessage() == null ? "" : e.getMessage();
        if (message.contains("Unknown database") || e.getErrorCode() == 1049) {
            System.out.println("    原因：库 javastudy 不存在。请先执行 sql/schema.sql 建库建表。");
        } else if (message.contains("doesn't exist") || e.getErrorCode() == 1146) {
            System.out.println("    原因：表不存在。请在 javastudy 库里执行 src/main/resources/sql/schema.sql。");
        } else if (e.getSQLState() != null && e.getSQLState().startsWith("08")) {
            System.out.println("    原因：连接失败。检查 MySQL 是否启动、DB_URL / DB_USER / DB_PASSWORD 是否正确。");
        } else if (e.getErrorCode() == 1045) {
            System.out.println("    原因：用户名或密码错误（Access denied），检查 DB_USER / DB_PASSWORD。");
        }
        System.out.println("    详细步骤见 stage-06-database/README.md 的「MySQL 准备」一节。");
    }
}
