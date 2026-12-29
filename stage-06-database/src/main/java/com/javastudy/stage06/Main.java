package com.javastudy.stage06;

import com.javastudy.stage06.jdbc.DbConfig;
import com.javastudy.stage06.jdbc.JdbcCrudDemo;
import com.javastudy.stage06.jdbc.SqlInjectionDemo;
import com.javastudy.stage06.jdbc.TransactionDemo;
import com.javastudy.stage06.miniorm.MiniOrmDemo;
import com.javastudy.stage06.practice.Stage06Practice;

/**
 * 阶段 6 统一入口：数据库与持久化。
 *
 * 【本节目标】
 * 1. 知道这一阶段要学的四块内容：SQL 与索引、JDBC、事务、ORM 原理。
 * 2. 在没有数据库的情况下也能跑完「迷你 ORM」与「SQL 注入原理」，理解 ORM 到底在做什么。
 * 3. 配了 DB_URL 之后，能跑真实的 JDBC 增删改查与事务（转账）演示。
 *
 * 【阅读顺序】
 * 步骤 1（学习地图 + 数据库准备）-> 步骤 2（迷你 ORM，不需要数据库）
 * -> 步骤 3（注入原理 + 真实 JDBC，需数据库）-> 步骤 4（练习参考答案）
 *
 * 【观察点】
 * - 步骤 3 会自动检测环境变量 DB_URL：没配就打印引导并跳过，绝不会抛异常中断。
 * - 演示数据都带 demo_ 前缀，跑完会自己清理，脚本可以反复执行。
 *
 * 运行方式：
 *   mvn -q -pl stage-06-database compile
 *   java -cp stage-06-database/target/classes com.javastudy.stage06.Main
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("阶段 6：数据库与持久化（SQL / 索引 / JDBC / 事务 / 迷你 ORM）");
        System.out.println();

        step1LearningMap();
        step2MiniOrm();
        step3Jdbc();
        step4PracticeAnswers();

        System.out.println("===== 小结与下一步 =====");
        System.out.println("小结：");
        System.out.println("1. 表设计先考虑「读写模式」：高频更新的库存单独一张表，金额用 DECIMAL，逻辑删除用 deleted。");
        System.out.println("2. 索引不是越多越好：唯一索引保证业务唯一，复合索引要按「最左前缀」贴合真实查询，");
        System.out.println("   列上套函数、前置通配符、隐式类型转换是三个最常见的索引失效场景。");
        System.out.println("3. JDBC 的四件套永远是：拿连接（池化）、预编译 SQL 带 ?、执行并映射结果集、按逆序关闭资源。");
        System.out.println("4. 事务只对同一个连接有效：setAutoCommit(false) -> 多条 SQL -> commit/rollback -> finally 恢复。");
        System.out.println("5. PreparedStatement 防注入的本质是「SQL 结构先定，参数只是数据」；MyBatis 的 #{} 就是它，${} 则是拼接。");
        System.out.println("6. ORM（MyBatis）的底层就是「注解/配置描述映射 + 反射读写字段 + 拼 SQL + 结果映射」，本阶段手写了一遍。");
        System.out.println("下一步（阶段 7 Web 与 HTTP 基础）：");
        System.out.println("- 用内嵌 Tomcat + Servlet 把这里的 CRUD 暴露成 REST 接口；");
        System.out.println("- 学会统一响应体、错误码、JSON 序列化与跨域处理；");
        System.out.println("- 之后阶段 8 才会用 Spring Boot + MyBatis 把这套东西工程化。");
    }

    private static void step1LearningMap() {
        System.out.println("===== 步骤 1：本节学习地图与数据库准备说明 =====");
        System.out.println("  本阶段四块内容，建议按顺序学：");
        System.out.println("    1) SQL 与表设计：src/main/resources/sql/ 下有三个脚本");
        System.out.println("       - schema.sql   7 张电商核心表（user/account/category/product/stock/orders/order_item），");
        System.out.println("                      每张表上方都写了「设计理由 + 索引选择原因」；");
        System.out.println("       - data.sql     每张表 5~10 行模拟数据，包含待支付、已取消、下架、库存告急等情况；");
        System.out.println("       - queries.sql  20 条由浅入深的查询 + 5 个 EXPLAIN 分析练习；");
        System.out.println("    2) ORM 原理：miniorm 包，用「注解 + 反射」手写 insert/select/update，不连数据库；");
        System.out.println("    3) JDBC：jdbc 包，真实连库做 CRUD、事务转账、SQL 注入对比；");
        System.out.println("    4) 练习：practice 包，5 条 SQL + 分页查询 + 给 ORM 加 delete + 5 道自测题。");
        System.out.println();
        System.out.println("  数据库准备（没有 MySQL 可以跳过，步骤 2 与步骤 3.1 不需要数据库）：");
        System.out.println("    第一步 安装并启动 MySQL 8，确认 `mysql -u root -p` 能登录；");
        System.out.println("    第二步 建库并建表（在 stage-06-database 目录下执行）：");
        System.out.println("           mysql -u root -p < src/main/resources/sql/schema.sql");
        System.out.println("    第三步 灌入模拟数据：");
        System.out.println("           mysql -u root -p javastudy < src/main/resources/sql/data.sql");
        System.out.println("    第四步 跑查询练习（也可以只把 queries.sql 贴进客户端逐条执行）：");
        System.out.println("           mysql -u root -p javastudy < src/main/resources/sql/queries.sql");
        System.out.println("    第五步 设置环境变量（当前 shell 有效）：");
        System.out.println("           export DB_URL='jdbc:mysql://localhost:3306/javastudy?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true'");
        System.out.println("           export DB_USER='root'");
        System.out.println("           export DB_PASSWORD='你的密码'");
        System.out.println("    第六步 重新运行本程序，步骤 3 会自动跑真实 JDBC 演示。");
        System.out.println();
        System.out.println("  当前环境检测：" + (DbConfig.isConfigured()
                ? "已配置 DB_URL，步骤 3 会连接数据库"
                : "未配置 DB_URL，步骤 3 只演示 SQL 注入原理并跳过真实连库"));
        System.out.println();
    }

    private static void step2MiniOrm() {
        System.out.println("===== 步骤 2：迷你 ORM（注解 + 反射，不需要数据库） =====");
        try {
            MiniOrmDemo.run();
        } catch (RuntimeException e) {
            // 理论不会走到这里；万一反射出问题也要保证整个流程不中断
            System.out.println("  迷你 ORM 演示中断：" + e.getClass().getSimpleName() + " - " + e.getMessage());
        }
        System.out.println();
    }

    private static void step3Jdbc() {
        System.out.println("===== 步骤 3：JDBC 与事务（需要 MySQL） =====");

        System.out.println("[3.1] SQL 注入原理（只打印 SQL，不连接数据库）");
        SqlInjectionDemo.run();
        System.out.println();

        System.out.println("[3.2] 数据库环境检测");
        if (!DbConfig.isConfigured()) {
            printDatabaseGuide();
            return;
        }
        System.out.println("  " + DbConfig.describe());
        System.out.println();

        System.out.println("[3.3] JDBC 增删改查");
        JdbcCrudDemo.run();
        System.out.println();

        System.out.println("[3.4] JDBC 事务（转账 + 回滚 + 保存点）");
        TransactionDemo.run();
        System.out.println();
    }

    /** 未配置数据库时的详细引导：告诉用户「下一步该做什么」，而不是只报一个错 */
    private static void printDatabaseGuide() {
        System.out.println("  未检测到环境变量 DB_URL，已跳过需要数据库的示例（这是预期行为，不是报错）。");
        System.out.println();
        System.out.println("  如果你现在没有 MySQL，可以先只学这两部分，不影响后续阶段：");
        System.out.println("    - 步骤 2 的迷你 ORM（注解 + 反射 + 拼 SQL，就是 MyBatis 的核心原理）；");
        System.out.println("    - sql/queries.sql 里的 20 条查询（贴到任意在线 MySQL 环境也能跑）。");
        System.out.println();
        System.out.println("  想跑真实 JDBC 的话，按下面五步做：");
        System.out.println("    1) 安装 MySQL 8 并启动；Windows 装 MySQL Installer，macOS 用 `brew install mysql && brew services start mysql`；");
        System.out.println("       不想装也可以用 Docker：");
        System.out.println("       docker run -d --name study-mysql -p 3306:3306 -e MYSQL_ROOT_PASSWORD=root123 -e MYSQL_DATABASE=javastudy mysql:8.0");
        System.out.println("    2) 建表：cd stage-06-database && mysql -u root -p < src/main/resources/sql/schema.sql");
        System.out.println("       （schema.sql 里已经包含 CREATE DATABASE javastudy 与 USE javastudy）");
        System.out.println("    3) 灌数据：mysql -u root -p javastudy < src/main/resources/sql/data.sql");
        System.out.println("    4) 设置环境变量（三条都要，密码按你自己的改）：");
        System.out.println("       export DB_URL='jdbc:mysql://localhost:3306/javastudy?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true'");
        System.out.println("       export DB_USER='root'");
        System.out.println("       export DB_PASSWORD='你的密码'");
        System.out.println("    5) 重新运行：java -cp stage-06-database/target/classes com.javastudy.stage06.Main");
        System.out.println();
        System.out.println("  常见问题：");
        System.out.println("    - Access denied (1045)：用户名/密码错了，检查 DB_USER / DB_PASSWORD；");
        System.out.println("    - Unknown database (1049)：库还没建，先执行 schema.sql；");
        System.out.println("    - Table doesn't exist (1146)：表没建，在 javastudy 库里执行 schema.sql；");
        System.out.println("    - Communications link failure：MySQL 没启动，或端口/主机写错。");
        System.out.println();
        System.out.println("  注意：环境变量只对「新开的终端」和「从该终端启动的进程」生效，");
        System.out.println("        在 IDE 里运行要在 Run Configuration 的 Environment variables 里单独设置。");
        System.out.println();
    }

    private static void step4PracticeAnswers() {
        System.out.println("===== 步骤 4：练习参考答案 =====");
        Stage06Practice.runAnswers();
        System.out.println();
    }
}
