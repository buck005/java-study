package com.javastudy.stage06.jdbc;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * 【本节目标】
 * 把「数据库连接信息」集中到一处：全部从环境变量读，代码里不出现任何密码。
 *
 * 【阅读顺序】
 * isConfigured -> url -> getConnection -> describe
 *
 * 【观察点】
 * - 本阶段所有数据库示例都必须先过 isConfigured()，没配置就优雅跳过（用户环境可能没装 MySQL）。
 * - 密码只从环境变量读，describe() 永远不会打印密码，避免日志泄露。
 * - JDBC 4 之后不需要 Class.forName("com.mysql.cj.jdbc.Driver")，驱动通过 SPI 自动注册；
 *   但 Maven 里必须把驱动声明成 runtime 依赖，否则运行期找不到。
 *
 * 环境变量示例（macOS / Linux）：
 *   export DB_URL='jdbc:mysql://localhost:3306/javastudy?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true'
 *   export DB_USER='root'
 *   export DB_PASSWORD='你的密码'
 *
 * Windows PowerShell：
 *   $env:DB_URL='jdbc:mysql://localhost:3306/javastudy?...'
 *   $env:DB_USER='root'
 *   $env:DB_PASSWORD='你的密码'
 */
public final class DbConfig {

    /** 默认连接串：只在已配置 DB_URL 的前提下作为兜底（例如只设了用户名密码的场景） */
    public static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/javastudy"
                    + "?useUnicode=true&characterEncoding=UTF-8"
                    + "&serverTimezone=Asia/Shanghai"
                    + "&useSSL=false&allowPublicKeyRetrieval=true";

    private DbConfig() {
        // 工具类不允许实例化
    }

    /** 是否配置了数据库：只认环境变量 DB_URL，避免「以为配了其实没配」 */
    public static boolean isConfigured() {
        String url = System.getenv("DB_URL");
        return url != null && !url.isBlank();
    }

    public static String url() {
        String url = System.getenv("DB_URL");
        return (url == null || url.isBlank()) ? DEFAULT_URL : url.trim();
    }

    public static String user() {
        String user = System.getenv("DB_USER");
        return (user == null || user.isBlank()) ? "root" : user.trim();
    }

    /** 密码可能是空字符串（本地免密），所以不能用 default 覆盖 */
    public static String password() {
        String password = System.getenv("DB_PASSWORD");
        return password == null ? "" : password;
    }

    /**
     * 获取连接。
     *
     * 为什么不自己维护连接池：本阶段只看 JDBC 本身；真实项目用 HikariCP，
     * 因为「每次 new 一个物理连接」要三次握手 + 认证，几十毫秒起步，QPS 高时直接把数据库打满。
     * 连接池的坑（阶段 9 细讲）：连接不归还就是连接泄漏，通常表现为「跑一段时间后全部超时」。
     */
    public static Connection getConnection() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", user());
        props.setProperty("password", password());
        // 连接超时，避免没装 MySQL 时卡住很久（单位毫秒）
        props.setProperty("connectTimeout", "3000");
        return DriverManager.getConnection(url(), props);
    }

    /** 打印当前配置（绝不包含密码），用于确认「我到底连的是哪个库」 */
    public static String describe() {
        return "URL=" + url() + ", USER=" + user() + ", PASSWORD=" + (password().isEmpty() ? "(空)" : "******");
    }
}
