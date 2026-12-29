package com.javastudy.stage05.practice;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 【本节目标】
 * 把阶段 5 的四个新特性（Lambda / Stream / Optional / record+sealed+switch）落到能写出来的程度。
 * 下面的 TODO 方法全是空的，请先自己实现，再运行 Main 里的参考答案对照。
 *
 * 【阅读顺序】
 * 先读 TODO 区每个方法的题目注释 -> 自己实现 -> 看文件末尾「===== 参考答案 =====」-> 跑 Main 看输出
 *
 * 【观察点】
 * - 参考答案不是唯一写法，但要注意：groupingBy 的默认 Map 实现是 HashMap，输出顺序不稳定，需要顺序就用 TreeMap。
 * - 用 record + sealed + switch 时，如果新增一种形状，编译器会直接提示你补 switch 分支。
 * - Optional 的价值在于「返回值类型上说清可能为空」，而不是把 null 换个写法。
 */
public class Stage05Practice {

    // ==================== 题目需要的公共数据结构 ====================

    /** 员工：练习 2、6 使用 */
    public record Employee(String name, String dept, double salary) {
    }

    public record Address(String city) {
    }

    public record Order(String orderNo, Address address) {
    }

    /** 封闭的形状体系：练习 3 使用 */
    public sealed interface Shape permits Circle, Rect {
    }

    public record Circle(double radius) implements Shape {
    }

    public record Rect(double width, double height) implements Shape {
    }

    // ===== TODO 区：请自己实现 =====

    /**
     * 任务 1：统计单词词频并返回出现次数最多的前 3 个单词（次数相同时按字母顺序）。
     * 提示：split("[^a-zA-Z]+") 切词 -> 转小写 -> filter 掉空串 -> groupingBy + counting -> 排序 -> limit -> map。
     */
    public static List<String> top3Words(String text) {
        // TODO: 自己实现。这里先返回空集合，保证能编译能运行。
        return List.of();
    }

    /**
     * 任务 2：按部门统计平均薪资，返回的 Map 要按部门名有序输出。
     * 提示：groupingBy 的三参数版本，第二个参数传 TreeMap::new 作为 Map 工厂。
     */
    public static Map<String, Double> avgSalaryByDept(List<Employee> employees) {
        // TODO: 自己实现。
        return Map.of();
    }

    /**
     * 任务 3：用 record + sealed + switch 实现面积计算器，要求不写 default。
     * 提示：sealed 已经限定只有 Circle 和 Rect，编译器能检查穷尽性。
     */
    public static double area(Shape shape) {
        // TODO: 自己实现。注意 switch 里用 record 解构直接拿半径/宽高。
        return 0.0;
    }

    /**
     * 任务 4：把嵌套判空改写成 Optional 链式调用，找不到城市时返回「未知城市」。
     * 提示：Optional.ofNullable(order).map(Order::address).map(Address::city).orElse("未知城市")。
     */
    public static String cityOfOrder(Order order) {
        // TODO: 自己实现。
        return "";
    }

    /**
     * 任务 5：把 List<List<Integer>> 拍平成一个 List<Integer>。
     * 提示：flatMap(List::stream)。
     */
    public static List<Integer> flatten(List<List<Integer>> data) {
        // TODO: 自己实现。
        return List.of();
    }

    /**
     * 任务 6：把 `names.stream().map(n -> n.toUpperCase())` 改写成方法引用形式。
     * 提示：String::toUpperCase。
     */
    public static List<String> upperNames(List<String> names) {
        // TODO: 自己实现。
        return List.of();
    }

    // ===== 参考答案 =====

    /** 参考答案 1：词频 Top3 */
    public static List<String> answerTop3Words(String text) {
        return Arrays.stream(text.split("[^a-zA-Z]+"))
                .map(String::toLowerCase)
                .filter(w -> !w.isEmpty())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream()
                // 先按次数倒序，次数相同再按单词字典序，保证结果稳定可测试
                .sorted((a, b) -> {
                    int byCount = Long.compare(b.getValue(), a.getValue());
                    return byCount != 0 ? byCount : a.getKey().compareTo(b.getKey());
                })
                .limit(3)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /** 参考答案 2：按部门统计平均薪资（TreeMap 保证输出有序） */
    public static Map<String, Double> answerAvgSalaryByDept(List<Employee> employees) {
        return employees.stream()
                .collect(Collectors.groupingBy(
                        Employee::dept,
                        TreeMap::new,
                        Collectors.averagingDouble(Employee::salary)));
    }

    /** 参考答案 3：record + sealed + switch，无 default */
    public static double answerArea(Shape shape) {
        return switch (shape) {
            case Circle(double radius) -> Math.PI * radius * radius;
            case Rect(double width, double height) -> width * height;
        };
    }

    /** 参考答案 4：Optional 链式改写嵌套判空 */
    public static String answerCityOfOrder(Order order) {
        return Optional.ofNullable(order)
                .map(Order::address)
                .map(Address::city)
                .filter(city -> !city.isBlank())
                .orElse("未知城市");
    }

    /** 参考答案 5：flatMap 拍平 */
    public static List<Integer> answerFlatten(List<List<Integer>> data) {
        return data.stream().flatMap(List::stream).collect(Collectors.toList());
    }

    /** 参考答案 6：方法引用 */
    public static List<String> answerUpperNames(List<String> names) {
        return names.stream().map(String::toUpperCase).collect(Collectors.toList());
    }

    // ==================== 运行参考答案 ====================

    public static void runAnswers() {
        System.out.println("  任务 1 词频 Top3");
        String text = "Java stream is powerful, stream is lazy. Java record is concise; lambda makes java fun.";
        System.out.println("    原文：" + text);
        System.out.println("    结果：" + answerTop3Words(text));

        System.out.println("  任务 2 按部门平均薪资");
        List<Employee> employees = List.of(
                new Employee("张三", "研发", 30000),
                new Employee("李四", "研发", 20000),
                new Employee("王五", "产品", 21000),
                new Employee("赵六", "运营", 18000));
        System.out.println("    结果（TreeMap 有序）：" + answerAvgSalaryByDept(employees));

        System.out.println("  任务 3 面积计算器");
        System.out.println("    Circle(r=2) 面积 = " + String.format("%.2f", answerArea(new Circle(2))));
        System.out.println("    Rect(3,4) 面积 = " + String.format("%.2f", answerArea(new Rect(3, 4))));

        System.out.println("  任务 4 Optional 改写嵌套判空");
        System.out.println("    正常订单：" + answerCityOfOrder(new Order("NO-1", new Address("杭州"))));
        System.out.println("    地址为空：" + answerCityOfOrder(new Order("NO-2", null)));
        System.out.println("    订单为空：" + answerCityOfOrder(null));

        System.out.println("  任务 5 flatMap 拍平");
        List<List<Integer>> nested = List.of(List.of(1, 2), List.of(3, 4, 5), List.of(6));
        System.out.println("    拍平前：" + nested);
        System.out.println("    拍平后：" + answerFlatten(nested));

        System.out.println("  任务 6 方法引用改写");
        System.out.println("    结果：" + answerUpperNames(List.of("java", "stream", "optional")));

        System.out.println("  对照方法：也可以直接把 TODO 方法体换成参考答案里的实现，然后改跑 top3Words(...) 等验证");
    }
}
