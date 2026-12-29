package com.javastudy.stage05;

import com.javastudy.stage05.lambda.LambdaDemo;
import com.javastudy.stage05.modern.PatternMatchingDemo;
import com.javastudy.stage05.modern.TextBlockDemo;
import com.javastudy.stage05.optional.OptionalDemo;
import com.javastudy.stage05.practice.Stage05Practice;
import com.javastudy.stage05.record.RecordDemo;
import com.javastudy.stage05.stream.StreamDemo;

/**
 * 阶段 5 统一入口：现代 Java 特性（JDK 8 → 21）。
 *
 * 【本节目标】
 * 按顺序跑完 Lambda、Stream、Optional、record、sealed + 模式匹配、文本块，形成对「现代 Java 写法」的整体感觉。
 *
 * 【阅读顺序】
 * 从步骤 1 依次往下看，每一步对应 src/main/java/com/javastudy/stage05 下的一个子包。
 *
 * 【观察点】
 * - 每个 Demo 的打印都是「结论 + 原因」，不要只看结论。
 * - 步骤 7 是练习参考答案，建议先自己写 practice 里的 TODO 再来看。
 *
 * 运行方式：
 *   mvn -q -pl stage-05-modernjava compile
 *   java -cp stage-05-modernjava/target/classes com.javastudy.stage05.Main
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("阶段 5：现代 Java 特性（Lambda / Stream / Optional / record / 模式匹配 / 文本块）");
        System.out.println();

        System.out.println("===== 步骤 1：Lambda 与函数式接口 =====");
        LambdaDemo.run();
        System.out.println();

        System.out.println("===== 步骤 2：Stream 流式处理 =====");
        StreamDemo.run();
        System.out.println();

        System.out.println("===== 步骤 3：Optional 消灭空指针 =====");
        OptionalDemo.run();
        System.out.println();

        System.out.println("===== 步骤 4：record 不可变数据载体 =====");
        RecordDemo.run();
        System.out.println();

        System.out.println("===== 步骤 5：sealed 与 switch 模式匹配 =====");
        PatternMatchingDemo.run();
        System.out.println();

        System.out.println("===== 步骤 6：文本块 =====");
        TextBlockDemo.run();
        System.out.println();

        System.out.println("===== 步骤 7：练习参考答案 =====");
        Stage05Practice.runAnswers();
        System.out.println();

        System.out.println("===== 小结与下一步 =====");
        System.out.println("小结：");
        System.out.println("1. Lambda 只是「函数式接口的实例」，本质仍是对象；this 指向外层实例，捕获的局部变量必须 effectively final。");
        System.out.println("2. Stream 是惰性的、一次性的处理管道：没有终端操作就什么都不算，复用会抛 IllegalStateException。");
        System.out.println("3. 并行流只适合「大数据 + 无状态 + 无副作用 + 易切分」，IO 密集请用阶段 4 的线程池或虚拟线程。");
        System.out.println("4. Optional 只用于方法返回值：orElse 传值（一定求值），orElseGet 传 Supplier（惰性）。");
        System.out.println("5. record 天生适合 DTO 与中间结果；不可变只到「引用层」，可变组件要在紧凑构造器里拷贝。");
        System.out.println("6. sealed + record + switch 模式匹配让「新增子类型」变成编译期错误，比 default 兜底安全。");
        System.out.println("7. 文本块解决多行字符串可读性，但不解决 SQL 注入，参数仍要用 ? 占位。");
        System.out.println("下一步（阶段 6 数据库与持久化）：");
        System.out.println("- 先把 src/main/resources/sql 里的建表与查询脚本跑一遍，练 SQL 与索引；");
        System.out.println("- 再看手写迷你 ORM（反射 + 注解），理解 MyBatis 到底在做什么；");
        System.out.println("- 最后用 JDBC 完成增删改查与事务，为阶段 8 的 MyBatis-Plus 打底。");
        System.out.println("- 阶段 6 会大量用到本阶段的 Optional（查询单条可能为空）与 record（查询结果载体）。");
    }
}
