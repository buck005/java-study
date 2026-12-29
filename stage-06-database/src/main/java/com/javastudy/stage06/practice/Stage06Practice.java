package com.javastudy.stage06.practice;

import com.javastudy.stage06.jdbc.DbConfig;
import com.javastudy.stage06.miniorm.annotation.Table;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * 【本节目标】
 * 1. 把 SQL 从「看得懂」练到「写得出」：5 条业务查询，覆盖聚合、分组、JOIN、时间范围、列间比较。
 * 2. 用 PreparedStatement 写一个带 LIMIT/OFFSET 的分页查询（注意参数化分页的限制与深分页问题）。
 * 3. 给 MiniORM 增加 delete 方法，理解「按主键删除」在 ORM 里到底生成了什么 SQL。
 * 4. 用 5 道自测题检查自己对索引与事务的理解。
 *
 * 【阅读顺序】
 * TODO 区 5 条 SQL -> 两个代码任务 -> 文件末尾「===== 参考答案 =====」-> 5 道自测题
 *
 * 【观察点】
 * - 没有 MySQL 也能跑：分页任务会自动检测环境并跳过，SQL 参考答案只打印不执行。
 * - 分页参数只能用于值，不能用于表名/列名/排序方向，这就是「不能全部参数化」的边界。
 */
public class Stage06Practice {

    // ===== TODO 区：SQL 练习 =====

    /**
     * SQL 任务 1：每个品类（category_id）按销量取 Top3 商品。
     * 要求：排除已取消订单（status <> 4），输出 category_id、product_id、product_name、sold_qty、名次。
     * 提示：窗口函数 ROW_NUMBER() OVER (PARTITION BY ... ORDER BY ...)，外面套一层派生表再过滤 rn <= 3。
     */
    public static String sqlCategoryTop3() {
        // TODO: 自己写 SQL（可以多行文本块）
        return "";
    }

    /**
     * SQL 任务 2：按下单用户所在城市统计下单用户数（同一用户多单只算一次）。
     * 要求：输出 city、buyer_count，按用户数倒序。
     * 提示：user JOIN orders，COUNT(DISTINCT user_id)。
     */
    public static String sqlBuyerCountByCity() {
        // TODO
        return "";
    }

    /**
     * SQL 任务 3：近 7 天每天的订单金额（排除取消单）。
     * 要求：输出 order_date、order_count、day_amount。
     * 提示：created_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)，按 DATE(created_at) 分组；
     * 注意范围条件要写在 created_at 列上才能走索引。
     */
    public static String sqlLast7DaysAmount() {
        // TODO
        return "";
    }

    /**
     * SQL 任务 4：未支付订单明细清单（订单号、用户名、手机号、商品名、数量、小计）。
     * 要求：只查 status = 0 且未删除的订单；没有明细的订单也要出现。
     * 提示：orders INNER JOIN user，再 LEFT JOIN order_item。
     */
    public static String sqlUnpaidOrderDetail() {
        // TODO
        return "";
    }

    /**
     * SQL 任务 5：库存低于预警阈值的商品（含当前库存与阈值）。
     * 要求：排除已删除商品，按库存升序。
     * 提示：stock JOIN product，条件是 quantity < warn_threshold（列与列比较）。
     */
    public static String sqlLowStockProducts() {
        // TODO
        return "";
    }

    // ==================== TODO 区：代码任务 ====================

    /**
     * 代码任务 1：用 PreparedStatement 实现分页查询（第 page 页，每页 size 条）。
     * 要求：返回 "id-username-city" 形式的字符串列表；没有数据库时打印提示并返回空集合。
     * 提示：LIMIT ? OFFSET ?，offset = (page - 1) * size；参数校验 page >= 1、size 在 1~100。
     */
    public static List<String> pageUsers(int page, int size) {
        // TODO
        return List.of();
    }

    /**
     * 代码任务 2：给 MiniORM 增加 deleteById 方法。
     * 要求：根据实体类的 @Table 找到表名，生成 DELETE FROM `表名` WHERE id = ?，返回是否删除成功。
     * 提示：真实实现见参考答案里的 answerDeleteSql 与随后的伪代码；
     * 在 SimpleOrm 里加方法时要注意：删除前先确认假数据库里有这一行，否则返回 false。
     */
    public static String deleteSqlOf(Class<?> entityType, long id) {
        // TODO
        return "";
    }

    // ===== 参考答案 =====

    /** 参考答案 1：每个品类销量 Top3（窗口函数 + 派生表过滤名次） */
    public static String answerSqlCategoryTop3() {
        return """
                SELECT category_id, product_id, product_name, sold_qty, rn
                FROM (SELECT p.category_id,
                             p.id            AS product_id,
                             p.name          AS product_name,
                             SUM(i.quantity) AS sold_qty,
                             ROW_NUMBER() OVER (PARTITION BY p.category_id
                                                ORDER BY SUM(i.quantity) DESC, p.id) AS rn
                      FROM product p
                               INNER JOIN order_item i ON i.product_id = p.id
                               INNER JOIN orders o ON o.id = i.order_id AND o.status <> 4
                      GROUP BY p.category_id, p.id, p.name) t
                WHERE rn <= 3
                ORDER BY category_id, rn;""";
    }

    /** 参考答案 2：按城市统计下单用户数 */
    public static String answerSqlBuyerCountByCity() {
        return """
                SELECT u.city,
                       COUNT(DISTINCT o.user_id) AS buyer_count
                FROM `user` u
                         INNER JOIN orders o ON o.user_id = u.id
                WHERE o.deleted = 0
                GROUP BY u.city
                ORDER BY buyer_count DESC;""";
    }

    /** 参考答案 3：近 7 天每天的订单金额 */
    public static String answerSqlLast7DaysAmount() {
        return """
                SELECT DATE(created_at)  AS order_date,
                       COUNT(*)          AS order_count,
                       SUM(total_amount) AS day_amount
                FROM orders
                WHERE deleted = 0
                  AND status <> 4
                  AND created_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
                GROUP BY DATE(created_at)
                ORDER BY order_date;""";
    }

    /** 参考答案 4：未支付订单明细 */
    public static String answerSqlUnpaidOrderDetail() {
        return """
                SELECT o.order_no,
                       u.username,
                       u.phone,
                       o.total_amount,
                       i.product_name,
                       i.quantity,
                       i.amount
                FROM orders o
                         INNER JOIN `user` u ON u.id = o.user_id
                         LEFT JOIN order_item i ON i.order_id = o.id
                WHERE o.status = 0
                  AND o.deleted = 0
                ORDER BY o.created_at DESC, i.id;""";
    }

    /** 参考答案 5：库存低于阈值的商品 */
    public static String answerSqlLowStockProducts() {
        return """
                SELECT p.id, p.name, s.quantity, s.warn_threshold
                FROM stock s
                         INNER JOIN product p ON p.id = s.product_id
                WHERE p.deleted = 0
                  AND s.quantity < s.warn_threshold
                ORDER BY s.quantity ASC;""";
    }

    /** 参考答案 1（代码）：分页查询。没有数据库时优雅跳过，不抛异常 */
    public static List<String> answerPageUsers(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            System.out.println("    参数非法：page 必须 >= 1，size 必须在 1~100 之间");
            return List.of();
        }
        if (!DbConfig.isConfigured()) {
            System.out.println("    未配置 DB_URL，跳过真实数据库分页演示（SQL 与实现已给出）");
            return List.of();
        }

        // LIMIT ? OFFSET ? 是 MySQL 支持的参数化写法；ORDER BY 的列名不能参数化，必须白名单
        String sql = "SELECT id, username, city FROM `user` WHERE deleted = 0 ORDER BY id LIMIT ? OFFSET ?";
        System.out.println("    执行 SQL：" + sql + " 参数：size=" + size + ", offset=" + (page - 1) * size);
        List<String> result = new ArrayList<>();
        try (Connection conn = DbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, size);
            ps.setInt(2, (page - 1) * size);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(rs.getLong("id") + "-" + rs.getString("username") + "-" + rs.getString("city"));
                }
            }
        } catch (SQLException e) {
            System.out.println("    查询失败（不影响学习流程）：" + e.getMessage());
            return List.of();
        }
        return result;
    }

    /** 参考答案 2（代码）：根据注解生成 DELETE 语句，这就是 SimpleOrm.deleteById 的核心一行 */
    public static String answerDeleteSql(Class<?> entityType, long id) {
        Table table = entityType.getAnnotation(Table.class);
        String tableName = (table != null && !table.name().isBlank())
                ? table.name()
                : entityType.getSimpleName().toLowerCase();
        return "DELETE FROM `" + tableName + "` WHERE id = " + id;
    }

    // ==================== 参考答案（代码任务 2 的完整实现提示） ====================
    //
    // 在 SimpleOrm 里加下面这个方法，就完成了「给 MiniORM 增加 delete」：
    //
    // public <T> boolean deleteById(Class<T> type, long id) {
    //     String table = tableName(type);
    //     String sql = "DELETE FROM `" + table + "` WHERE id = " + id;
    //     System.out.println("[SimpleORM] 生成 SQL: " + sql);
    //     Map<Long, Map<String, Object>> tableData = fakeDatabase.get(table);
    //     if (tableData == null || tableData.remove(id) == null) {
    //         System.out.println("[SimpleORM] 删除失败：id=" + id + " 不存在（对应 affected rows = 0）");
    //         return false;
    //     }
    //     System.out.println("[SimpleORM] 删除成功（对应 affected rows = 1），剩余行数 " + tableData.size());
    //     return true;
    // }
    //
    // 换成真实 JDBC 就是：
    //     String sql = "DELETE FROM `user` WHERE id = ?";
    //     try (PreparedStatement ps = conn.prepareStatement(sql)) {
    //         ps.setLong(1, id);
    //         return ps.executeUpdate() == 1;
    //     }
    //
    // 进阶思考：为什么真实项目很少直接 DELETE？
    //   - 订单、用户这类数据要留痕（审计、对账），所以用 deleted = 1 做逻辑删除；
    //   - 逻辑删除后所有查询都要带 deleted = 0，索引设计也要考虑这个字段（见 schema.sql 注释）。

    // ==================== 5 道索引 / 事务自测题 ====================
    //
    // 问题 1：给 user.city 建了普通索引，为什么 WHERE city = '杭州' 能走索引，而 WHERE DATE(created_at) = '2026-12-25' 不能？
    //   答：B+ 树索引存的是「列的原始值」，只能按列值做等值/范围定位。
    //       列被函数（DATE(...)）包住后，索引里没有「函数结果」这一项，只能逐行计算再比较，于是全表扫描。
    //       改写成 created_at >= '2026-12-25 00:00:00' AND created_at < '2026-12-26 00:00:00' 就能走索引。
    //
    // 问题 2：复合索引 (user_id, created_at) 在什么情况下能用？只用 created_at 查询能用吗？
    //   答：遵循最左前缀：能用于 (user_id)、(user_id, created_at) 这类「从最左列开始连续使用」的条件。
    //       只用 created_at 无法复用（除非 MySQL 8 走索引跳跃扫描且列区分度合适，别指望它），
    //       所以 schema.sql 里额外给 created_at 建了单列索引。
    //
    // 问题 3：为什么余额扣减要写 UPDATE account SET balance = balance - ? WHERE id = ? AND balance >= ?，
    //        而不是先 SELECT balance 再 UPDATE？
    //   答：先读后写在并发下会丢失更新：两个请求读到同一个余额，各自扣减后写回，只会生效一次。
    //       把减法交给数据库，一条 SQL 内部对行加锁，MySQL 保证同一行的更新串行执行；
    //       balance >= ? 让「余额不足」在条件里就被拦住，受影响行数为 0 即失败。
    //
    // 问题 4：MySQL InnoDB 默认隔离级别是什么？它靠什么避免不可重复读？会出现幻读吗？
    //   答：默认 REPEATABLE READ（可重复读）。靠 MVCC（undo log + 一致性读视图）实现：
    //       同一事务里多次快照读看到的是同一个版本，因此不会出现不可重复读。
    //       当前读（SELECT ... FOR UPDATE、UPDATE）读到最新数据；InnoDB 还用间隙锁（next-key lock）
    //       在很大程度上避免了幻读，但并非所有场景都绝对没有。
    //
    // 问题 5：EXPLAIN 结果里 type=ALL 说明什么？还有哪些常见的优化信号？
    //   答：type=ALL 表示全表扫描，数据量大时是性能红线。其它信号：
    //       - using filesort：发生额外排序（通常是排序字段与索引顺序不一致）；
    //       - using temporary：用了临时表（多见于 GROUP BY 与 ORDER BY 不一致）；
    //       - using index：覆盖索引，不需要回表，是好事；
    //       - rows 很大而实际结果很少：索引选择性差，考虑调整索引列顺序或增加过滤条件。

    // ==================== 运行参考答案 ====================

    public static void runAnswers() {
        System.out.println("  SQL 任务 1：每个品类销量 Top3");
        System.out.println(answerSqlCategoryTop3());
        System.out.println();

        System.out.println("  SQL 任务 2：按城市统计下单用户数");
        System.out.println(answerSqlBuyerCountByCity());
        System.out.println();

        System.out.println("  SQL 任务 3：近 7 天每天订单金额");
        System.out.println(answerSqlLast7DaysAmount());
        System.out.println();

        System.out.println("  SQL 任务 4：未支付订单明细（LEFT JOIN 保证无明细订单也出现）");
        System.out.println(answerSqlUnpaidOrderDetail());
        System.out.println();

        System.out.println("  SQL 任务 5：库存低于阈值的商品");
        System.out.println(answerSqlLowStockProducts());
        System.out.println();

        System.out.println("  代码任务 1：PreparedStatement 分页查询（第 1 页，每页 3 条）");
        List<String> page1 = answerPageUsers(1, 3);
        if (page1.isEmpty()) {
            System.out.println("    结果为空（未配置数据库或库里没数据）");
        } else {
            page1.forEach(row -> System.out.println("    " + row));
        }
        System.out.println();

        System.out.println("  代码任务 2：MiniORM 的 delete 语句生成");
        System.out.println("    对 User 实体生成：" + answerDeleteSql(com.javastudy.stage06.miniorm.entity.User.class, 1001L));
        System.out.println("    实现思路与真实 JDBC 写法见本文件注释「参考答案（代码任务 2 的完整实现提示）」");
        System.out.println();

        System.out.println("  5 道索引 / 事务自测题在本文件底部注释里，先自己回答再看参考答案");
    }
}
