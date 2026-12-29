package com.javastudy.stage03;

import com.javastudy.stage03.collection.HashMapPrincipleDemo;
import com.javastudy.stage03.collection.IteratorDemo;
import com.javastudy.stage03.collection.ListDemo;
import com.javastudy.stage03.collection.MapDemo;
import com.javastudy.stage03.collection.SetDemo;
import com.javastudy.stage03.datetime.DateTimeDemo;
import com.javastudy.stage03.exception.ExceptionDemo;
import com.javastudy.stage03.generics.GenericsDemo;
import com.javastudy.stage03.io.IoDemo;
import com.javastudy.stage03.nio.NioDemo;
import com.javastudy.stage03.number.BigDecimalAndWrapperDemo;
import com.javastudy.stage03.practice.Stage03Practice;
import com.javastudy.stage03.string.StringDemo;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【本节目标】
 * 阶段 3（核心类库）的统一入口：按顺序跑完 12 个知识点 + 1 组练习题，最后给出小结与下一步。
 *
 * 【阅读顺序】
 * 按控制台输出的「步骤 N」顺序读，每一步对应一个 Demo 类：
 * 步骤 1~3 是字符串/数字/日期这些「天天用」的类，
 * 步骤 4~8 是集合框架（本阶段重点），
 * 步骤 9~10 是泛型与异常，
 * 步骤 11~12 是 IO/NIO，
 * 步骤 13 是练习题参考答案。
 *
 * 【观察点】
 * - 每个 Demo 都自己处理了异常，所以整个程序跑完不会因为未捕获异常中断。
 * - 练习题部分的输入数据在 {@link #preparePracticeData()} 里造好，输出可复现。
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("################ 阶段 3：核心类库 ################");

        step(1, "字符串：不可变、常量池、== 与 equals、编码");
        StringDemo.run();

        step(2, "数字：包装类、Integer 缓存、BigDecimal 金额计算");
        BigDecimalAndWrapperDemo.run();

        step(3, "日期时间：LocalDate/LocalDateTime/Instant/时区");
        DateTimeDemo.run();

        step(4, "集合 List：ArrayList/LinkedList、遍历、不可变陷阱");
        ListDemo.run();

        step(5, "集合 Set：去重、equals/hashCode、TreeSet 排序");
        SetDemo.run();

        step(6, "集合 Map：getOrDefault/computeIfAbsent/merge、遍历、按值排序");
        MapDemo.run();

        step(7, "HashMap 原理：扰动、桶定位、链表、扩容");
        HashMapPrincipleDemo.run();

        step(8, "迭代器：for-each 本质、ConcurrentModificationException");
        IteratorDemo.run();

        step(9, "泛型：泛型类/方法/接口、类型擦除、通配符 PECS");
        GenericsDemo.run();

        step(10, "异常：体系、受检异常、finally、try-with-resources、自定义异常");
        ExceptionDemo.run();

        step(11, "IO：File、字节流、字符流、转换流、序列化");
        IoDemo.run();

        step(12, "NIO：Path/Files、walk、Channel + ByteBuffer");
        NioDemo.run();

        step(13, "练习：6 个任务的参考答案");
        runPractice();

        summary();
    }

    private static void step(int number, String title) {
        System.out.println();
        System.out.println("===== 步骤 " + number + "：" + title + " =====");
    }

    /** 跑练习题的参考答案，并把结果和期望值逐条对照打印。 */
    private static void runPractice() {
        // 任务 1：词频统计
        String text = "Java java GO go Java kotlin JAVA";
        Map<String, Integer> wordCount = Stage03Practice.answer1CountWords(text);
        System.out.println("任务1 词频统计 = " + wordCount);
        System.out.println("      期望 java=4, go=2, kotlin=1（大小写不敏感，次数降序）");

        // 任务 2：去重保序
        List<String> raw = List.of("b", "a", "b", "c", "a", "d");
        List<String> distinct = Stage03Practice.answer2DistinctInOrder(raw);
        System.out.println("任务2 去重保序 = " + raw + " -> " + distinct);
        System.out.println("      期望 [b, a, c, d]");

        // 任务 3：Map<String, List<Integer>> 求和
        Map<String, List<Integer>> grouped = new LinkedHashMap<>();
        grouped.put("张三", List.of(90, 85, 77));
        grouped.put("李四", List.of(60, 60));
        grouped.put("王五", new ArrayList<>());
        Map<String, Integer> sums = Stage03Practice.answer3SumValues(grouped);
        System.out.println("任务3 分组求和 = " + sums);
        System.out.println("      期望 张三=252, 李四=120, 王五=0（空列表得 0，不是 null）");

        // 任务 4：金额分摊且总额守恒
        BigDecimal amount = new BigDecimal("100.00");
        List<BigDecimal> shares = Stage03Practice.answer4SplitAmount(amount, 3);
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal share : shares) {
            total = total.add(share);
        }
        System.out.println("任务4 100 元分给 3 人 = " + shares + "，合计 = " + total);
        System.out.println("      期望 [33.33, 33.33, 33.34]，合计正好 100.00");

        // 任务 5：统计目录下 .java 总行数
        Path practiceDir = preparePracticeData();
        long javaLines = Stage03Practice.answer5CountJavaLines(practiceDir);
        System.out.println("任务5 " + practiceDir + " 下 .java 总行数 = " + javaLines);
        System.out.println("      期望 4 行（A.java 3 行 + sub/B.java 1 行，C.txt 不计入）");

        // 任务 6：自定义异常 + try-with-resources
        Path textFile = practiceDir.resolve("sample.txt");
        try {
            String firstLine = Stage03Practice.answer6ReadFirstLine(textFile);
            System.out.println("任务6 读取第一行 = " + firstLine + "（期望：第一行：阶段3 练习）");
        } catch (Stage03Practice.PracticeException ex) {
            System.out.println("任务6 不应该失败：" + ex.getMessage());
        }
        try {
            Stage03Practice.answer6ReadFirstLine(practiceDir.resolve("not-exists.txt"));
        } catch (Stage03Practice.PracticeException ex) {
            System.out.println("任务6 读取不存在的文件 -> 自定义异常：" + ex.getMessage()
                    + "，cause = " + ex.getCause());
        }
    }

    /** 造练习题需要的文件，全部放在临时目录，保证不依赖工程里的真实文件，也不会污染仓库。 */
    private static Path preparePracticeData() {
        Path dir = Paths.get(System.getProperty("java.io.tmpdir"), "javastudy-stage03", "practice-java");
        try {
            Files.createDirectories(dir.resolve("sub"));
            Files.writeString(dir.resolve("A.java"),
                    "public class A {\n    int a = 1;\n}\n", StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("sub/B.java"),
                    "public class B {}\n", StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("C.txt"),
                    "这不是 java 文件，不应计入\n", StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("sample.txt"),
                    "第一行：阶段3 练习\n第二行：忽略\n", StandardCharsets.UTF_8);
        } catch (IOException ex) {
            System.out.println("准备练习数据失败：" + ex.getMessage());
        }
        return dir;
    }

    /** 小结与下一步：把本阶段的重点压缩成一张清单。 */
    private static void summary() {
        System.out.println();
        System.out.println("===== 小结 =====");
        System.out.println("1. String 不可变：所有「修改」都返回新对象，比较内容一律 equals。");
        System.out.println("2. 金额用 BigDecimal：字符串构造、除法给精度与舍入模式、比较用 compareTo。");
        System.out.println("3. 日期用 java.time：LocalXxx 不带时区，Instant 是时间戳，跨时区用 ZonedDateTime。");
        System.out.println("4. 集合选型：List 默认 ArrayList；去重 HashSet、保序 LinkedHashSet、排序 TreeSet；");
        System.out.println("   Map 默认 HashMap，需要顺序用 LinkedHashMap，需要按 key 排序用 TreeMap。");
        System.out.println("5. HashMap = 扰动 + (n-1)&hash 定位桶 + 链表（长到 8 且容量 64 树化）+ 0.75 阈值翻倍扩容。");
        System.out.println("6. 遍历中删除只用 iterator.remove / removeIf，否则 ConcurrentModificationException。");
        System.out.println("7. 泛型只活在编译期，通配符按 PECS：读用 extends，写用 super。");
        System.out.println("8. 异常：受检异常必须处理，finally 里别 return，资源关闭交给 try-with-resources。");
        System.out.println("9. IO/NIO：文本用字符流 + 显式 UTF-8，文件读写优先 Files，大文件用 Channel + ByteBuffer。");

        System.out.println();
        System.out.println("===== 下一步 =====");
        System.out.println("进入阶段 4：并发编程与 JVM 基础（stage-04-concurrency）。");
        System.out.println("建议先做三件事：");
        System.out.println("  1) 把 practice/Stage03Practice.java 里的 6 个 TODO 自己写一遍；");
        System.out.println("  2) 不看注释口述 HashMap 的 put 流程与扩容规则；");
        System.out.println("  3) 想想「为什么 ArrayList 默认比 LinkedList 快」，再从阶段 4 的内存模型找答案。");
    }
}
