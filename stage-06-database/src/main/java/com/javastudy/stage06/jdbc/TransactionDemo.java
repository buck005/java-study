package com.javastudy.stage06.jdbc;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;

/**
 * 【本节目标】
 * 用转账业务把 JDBC 事务讲透：关闭自动提交、扣款 + 入账、异常回滚、保存点（Savepoint）。
 *
 * 【阅读顺序】
 * run（整体流程）-> transfer（标准事务）-> debit / credit（原子更新）-> transferWithSavepoint
 *
 * 【观察点】
 * - 事务的四步：setAutoCommit(false) -> 若干条 SQL -> commit() / rollback() -> 恢复 setAutoCommit(true)。
 * - 余额扣减必须写成 `balance = balance - ? WHERE balance >= ?`：
 *   如果先 SELECT 再 UPDATE，两个并发请求会读到同一个余额，造成超卖/透支（经典并发问题）。
 * - 保存点允许「只回滚一段」，用于「主流程保留、附加步骤失败不致命」的场景。
 * - 事务默认隔离级别是 REPEATABLE READ（MySQL InnoDB），靠 MVCC 实现可重复读，不是靠加锁读。
 */
public class TransactionDemo {

    private static final String DEMO_PREFIX = "demo_tx_";

    public static void run() {
        System.out.println("  连接配置：" + DbConfig.describe());
        try (Connection conn = DbConfig.getConnection()) {
            cleanup(conn);

            String tag = String.valueOf(System.currentTimeMillis());
            long fromUser = insertUser(conn, DEMO_PREFIX + "from_" + tag);
            long toUser = insertUser(conn, DEMO_PREFIX + "to_" + tag);
            long fromAccount = insertAccount(conn, fromUser, new BigDecimal("1000.00"));
            long toAccount = insertAccount(conn, toUser, new BigDecimal("500.00"));
            System.out.println("  已准备两个演示账户：" + fromAccount + "（1000.00）与 " + toAccount + "（500.00）");

            System.out.println();
            System.out.println("  场景一：正常转账 200.00（扣款 + 入账在同一事务里）");
            transfer(conn, fromAccount, toAccount, new BigDecimal("200.00"));
            printBalances(conn, "转账后", fromAccount, toAccount);

            System.out.println();
            System.out.println("  场景二：入账目标不存在，验证回滚（扣款必须被撤销）");
            transfer(conn, fromAccount, 999999L, new BigDecimal("100.00"));
            printBalances(conn, "回滚后（余额应与转账前一致）", fromAccount, toAccount);

            System.out.println();
            System.out.println("  场景三：保存点，只回滚「出错的那一段」");
            transferWithSavepoint(conn, fromAccount, toAccount, new BigDecimal("50.00"));
            printBalances(conn, "保存点事务提交后", fromAccount, toAccount);

            System.out.println();
            cleanup(conn);
            System.out.println("  演示数据已清理");

            System.out.println();
            System.out.println("  必须记住的几点：");
            System.out.println("  1) 每个 Connection 默认 autoCommit = true，也就是「每条 SQL 一个事务」，");
            System.out.println("     转账这种多条 SQL 的业务必须显式关掉自动提交，否则扣了款没入账就成了事故。");
            System.out.println("  2) 事务只对「同一个连接」有效：连接池拿到的两个连接属于两个事务，别跨连接做事务。");
            System.out.println("  3) rollback 要放在 catch 里，commit 之前任何一步抛异常都不能提交。");
            System.out.println("  4) 保存点用于「部分回滚」；MySQL 支持，Oracle/PostgreSQL 也支持，但不要滥用。");
            System.out.println("  5) 隔离级别：读未提交 / 读已提交 / 可重复读（InnoDB 默认）/ 串行化。");
            System.out.println("     MySQL 的可重复读靠 MVCC（快照读）实现，所以「同一事务里两次查询结果一致」。");
            System.out.println("  6) 死锁：两个事务互相等对方的行锁，InnoDB 会自动检测并回滚其中一个，应用要能重试。");
        } catch (SQLException e) {
            JdbcCrudDemo.printSqlException(e);
        }
    }

    /**
     * 标准事务转账：任何一步失败都整体回滚。
     *
     * 关键点：finally 里恢复 autoCommit。连接是池化的，
     * 如果把 autoCommit=false 的连接还回池子，下一个使用者会莫名其妙「提交不生效」。
     */
    private static boolean transfer(Connection conn, long fromAccountId, long toAccountId, BigDecimal amount) {
        System.out.println("  转账 " + amount + "：账户 " + fromAccountId + " -> 账户 " + toAccountId);
        try {
            conn.setAutoCommit(false);
            System.out.println("    setAutoCommit(false)，事务开始");

            int debited = debit(conn, fromAccountId, amount);
            System.out.println("    扣款影响行数 = " + debited);
            if (debited != 1) {
                throw new SQLException("扣款失败：账户不存在或余额不足");
            }

            int credited = credit(conn, toAccountId, amount);
            System.out.println("    入账影响行数 = " + credited);
            if (credited != 1) {
                throw new SQLException("入账失败：目标账户不存在（id=" + toAccountId + "）");
            }

            conn.commit();
            System.out.println("    commit 提交成功，两笔更新同时生效");
            return true;
        } catch (SQLException e) {
            try {
                conn.rollback();
                System.out.println("    rollback 已回滚，扣款被撤销：" + e.getMessage());
            } catch (SQLException rollbackError) {
                System.out.println("    回滚本身也失败了：" + rollbackError.getMessage());
            }
            return false;
        } finally {
            try {
                conn.setAutoCommit(true);
                System.out.println("    恢复 autoCommit = true（连接要还回池子，状态必须还原）");
            } catch (SQLException ignored) {
                // 恢复失败通常意味着连接已不可用，真实项目里应销毁该连接
            }
        }
    }

    /** 保存点演示：扣款成功后设保存点，入账失败只回滚到保存点，再改用正确账户入账 */
    private static void transferWithSavepoint(Connection conn, long fromAccountId, long toAccountId, BigDecimal amount) {
        System.out.println("  带保存点的转账 " + amount + "：账户 " + fromAccountId + " -> 账户 " + toAccountId);
        try {
            conn.setAutoCommit(false);

            int debited = debit(conn, fromAccountId, amount);
            if (debited != 1) {
                throw new SQLException("扣款失败：账户不存在或余额不足");
            }
            Savepoint savepoint = conn.setSavepoint("after_debit");
            System.out.println("    扣款成功，设置保存点 after_debit");

            try {
                int credited = credit(conn, 999999L, amount);
                if (credited != 1) {
                    throw new SQLException("入账失败：目标账户不存在");
                }
            } catch (SQLException e) {
                conn.rollback(savepoint);
                System.out.println("    回滚到保存点（扣款仍然保留）：" + e.getMessage());
            }

            int credited = credit(conn, toAccountId, amount);
            if (credited != 1) {
                throw new SQLException("改用正确账户后仍然入账失败");
            }
            conn.commit();
            System.out.println("    重新入账成功并 commit：扣款 + 入账都生效");
        } catch (SQLException e) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
                // 忽略，下面统一打印业务消息
            }
            System.out.println("    整体回滚：" + e.getMessage());
        } finally {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ignored) {
                // 同上
            }
        }
    }

    /**
     * 扣款：把「减余额」交给数据库算，同时用 balance >= ? 兜住余额不足。
     * 这一条 SQL 就是「乐观并发控制」的最小形态：不锁行、不加版本号也能保证不会扣成负数。
     */
    private static int debit(Connection conn, long accountId, BigDecimal amount) throws SQLException {
        String sql = "UPDATE account SET balance = balance - ?, version = version + 1 "
                + "WHERE id = ? AND balance >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setLong(2, accountId);
            ps.setBigDecimal(3, amount);
            return ps.executeUpdate();
        }
    }

    /** 入账：直接加，返回受影响行数，0 表示账户不存在（调用方据此抛异常触发回滚） */
    private static int credit(Connection conn, long accountId, BigDecimal amount) throws SQLException {
        String sql = "UPDATE account SET balance = balance + ?, version = version + 1 WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setLong(2, accountId);
            return ps.executeUpdate();
        }
    }

    private static long insertUser(Connection conn, String username) throws SQLException {
        String sql = "INSERT INTO `user` (username, password_hash, city, status) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, "$2a$10$demoHashPlaceholder");
            ps.setString(3, "杭州");
            ps.setInt(4, 1);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new SQLException("没有拿到自增主键");
            }
        }
    }

    private static long insertAccount(Connection conn, long userId, BigDecimal balance) throws SQLException {
        String sql = "INSERT INTO account (user_id, balance, version) VALUES (?, ?, 0)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, userId);
            ps.setBigDecimal(2, balance);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new SQLException("没有拿到账户自增主键");
            }
        }
    }

    /** 打印两个账户的余额与版本号，用来验证回滚是否真的生效 */
    private static void printBalances(Connection conn, String label, long firstAccountId, long secondAccountId)
            throws SQLException {
        String sql = "SELECT id, balance, version FROM account WHERE id IN (?, ?) ORDER BY id";
        StringBuilder sb = new StringBuilder();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, firstAccountId);
            ps.setLong(2, secondAccountId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (sb.length() > 0) {
                        sb.append("；");
                    }
                    sb.append("账户 ").append(rs.getLong("id"))
                            .append(" 余额 ").append(rs.getBigDecimal("balance").toPlainString())
                            .append(" 版本 ").append(rs.getInt("version"));
                }
            }
        }
        System.out.println("  " + label + "：" + sb);
    }

    /** 清理演示数据：先删子表引用（account），再删 user；演示数据统一带 demo_tx_ 前缀 */
    private static void cleanup(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE a FROM account a INNER JOIN `user` u ON u.id = a.user_id WHERE u.username LIKE ?")) {
            ps.setString(1, DEMO_PREFIX + "%");
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM `user` WHERE username LIKE ?")) {
            ps.setString(1, DEMO_PREFIX + "%");
            ps.executeUpdate();
        }
    }
}
