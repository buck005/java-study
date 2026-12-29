package com.javastudy.stage06.jdbc;

/**
 * 【本节目标】
 * 看清 SQL 注入的原理，以及为什么 PreparedStatement（? 占位）能防住它。
 * 本类不连接数据库，只把「拼接出来的 SQL」和「预编译 SQL + 参数」打印出来对比。
 *
 * 【阅读顺序】
 * 拼接版 SQL -> 攻击者输入如何改写语义 -> 预编译版如何阻断 -> MyBatis 的 #{} 与 ${}
 *
 * 【观察点】
 * - 注入的本质不是「引号没转义」，而是「用户输入被当成了 SQL 语法的一部分」。
 * - 预编译的做法是「SQL 结构先定好，参数后传」，参数永远只是数据，不可能变成语法。
 * - MyBatis 里 #{} 走预编译，${} 是字符串替换（拼接），所以 ${} 能注入、#{} 不能。
 */
public class SqlInjectionDemo {

    public static void run() {
        // 攻击者输入：闭合引号 + 恒真条件，把「只查杭州」变成「查全部」
        String attackInput = "杭州' OR '1'='1";

        System.out.println("  正常输入：杭州");
        String normalSql = buildSql("杭州");
        System.out.println("    拼接出来的 SQL：" + normalSql);

        System.out.println("  恶意输入：" + attackInput);
        String injectedSql = buildSql(attackInput);
        System.out.println("    拼接出来的 SQL：" + injectedSql);
        System.out.println("    这条 SQL 在数据库里等价于：SELECT ... FROM `user` WHERE city = '杭州' OR '1'='1'");
        System.out.println("    '1'='1' 恒真，于是整张表都被查出来 —— 这就是注入。");

        // 更危险的写法：删表（这里只打印，绝不执行）
        String dropInput = "杭州'; DROP TABLE `user`; -- ";
        System.out.println("  更危险的输入：" + dropInput);
        System.out.println("    拼接出来的 SQL：" + buildSql(dropInput));
        System.out.println("    如果驱动允许多语句执行（allowMultiQueries=true），这条会真的把表删掉。");

        // 数字型参数同样会被注入：因为拼接时根本不加引号
        String numberInput = "1 OR 1=1";
        System.out.println("  数字型拼接：" + "SELECT id FROM orders WHERE id = " + numberInput);
        System.out.println("    没有引号也照样注入，很多人以为「数字参数安全」是错的。");

        System.out.println();
        System.out.println("  正确做法：PreparedStatement 用 ? 占位");
        String preparedSql = buildPreparedSql();
        System.out.println("    SQL 模板（结构固定）：" + preparedSql);
        System.out.println("    绑定参数 1 = " + attackInput);
        System.out.println("    数据库看到的执行计划：先编译 " + preparedSql + "，再把参数填进占位符");
        System.out.println("    无论参数里有多少引号、OR、分号，都只是「一个字符串值」，永远改不了 SQL 结构。");

        System.out.println();
        System.out.println("  JDBC 侧的真实写法（伪代码）：");
        System.out.println("    String sql = \"SELECT id, username FROM `user` WHERE city = ?\";");
        System.out.println("    try (PreparedStatement ps = conn.prepareStatement(sql)) {");
        System.out.println("        ps.setString(1, userInput);   // 参数单独传输，驱动负责转义与类型化");
        System.out.println("        try (ResultSet rs = ps.executeQuery()) { ... }");
        System.out.println("    }");
        System.out.println("  额外收益：SQL 只编译一次，循环执行时更快，还能被数据库缓存执行计划。");

        System.out.println();
        System.out.println("  与 MyBatis 的对照：");
        System.out.println("    #{} -> 生成 ? 占位符 + setXxx 绑定参数，安全（默认都用它）");
        System.out.println("    ${} -> 直接字符串替换，危险，只允许用在「不能参数化」的地方，且必须白名单校验");
        System.out.println("    不能参数化的典型例子：ORDER BY ${sortColumn}、表名、LIMIT ${size}");
        System.out.println("    这类场景的正确做法是「把允许的值写死成枚举/白名单」，而不是相信前端传参。");
    }

    /** 反面写法：用户输入直接拼进 SQL 字符串 */
    private static String buildSql(String userInput) {
        return "SELECT id, username FROM `user` WHERE city = '" + userInput + "'";
    }

    /** 正面写法：只看 SQL 模板长什么样，参数留给 PreparedStatement 绑定 */
    private static String buildPreparedSql() {
        return "SELECT id, username FROM `user` WHERE city = ?";
    }
}
