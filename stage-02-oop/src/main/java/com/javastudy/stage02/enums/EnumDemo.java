package com.javastudy.stage02.enums;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * 【本节目标】
 * 1. 掌握枚举的常用 API：values()、valueOf()、name()、ordinal()，并知道 ordinal 不该写进数据库。
 * 2. 学会用枚举做 switch 分派（传统形式与箭头形式），并理解枚举比较为什么可以直接用 ==。
 * 3. 认识 EnumMap / EnumSet：专门为枚举优化的集合，比 HashMap / HashSet 更快也更省内存。
 *
 * 【阅读顺序】
 * demoBasics -> demoSwitch -> demoLookup -> demoEnumMap -> demoEnumSet -> demoStateMachine。
 *
 * 【观察点】
 * - 每个常量的 ordinal 就是声明顺序（0 开始），一旦调整声明顺序，ordinal 全变。
 * - EnumMap 的输出按枚举声明顺序，而不是插入顺序。
 * - canTransitTo 把非法流转全部判成 false。
 */
public class EnumDemo {

    public static void run() {
        demoBasics();
        demoSwitch();
        demoLookup();
        demoEnumMap();
        demoEnumSet();
        demoStateMachine();
    }

    private static void demoBasics() {
        System.out.println("--- 枚举常量一览 ---");
        for (OrderStatus status : OrderStatus.values()) {
            // values() 每次调用都会复制一份数组（这点在性能敏感的循环里要注意）
            System.out.println("  name=" + status.name()
                    + "，ordinal=" + status.ordinal()
                    + "，code=" + status.getCode()
                    + "，desc=" + status.getDesc()
                    + "，toString=" + status);
        }

        // 枚举是类：它的父类是 java.lang.Enum，每个常量都是本类的静态实例
        System.out.println("枚举的真实类型：" + OrderStatus.PAID.getClass().getName());
        System.out.println("枚举的父类：" + OrderStatus.PAID.getClass().getSuperclass().getName());
        System.out.println("是不是单例：OrderStatus.PAID == OrderStatus.PAID -> " + (OrderStatus.PAID == OrderStatus.PAID));
        System.out.println("所以枚举比较永远用 ==，不需要 equals（既安全又不会 NPE）。");
        System.out.println("与前端对比：JS 里常用 Object.freeze({ CREATED: 10 }) 模拟枚举，TS 用 enum / const 对象，");
        System.out.println("           Java 的 enum 是语言级特性，能带方法、能实现接口、能被 switch 穷尽检查。");
    }

    private static void demoSwitch() {
        OrderStatus status = OrderStatus.SHIPPED;

        // 传统 switch：case 后面直接写常量名（不能写 OrderStatus.PAID）
        switch (status) {
            case CREATED:
                System.out.println("传统 switch：订单刚创建，等待支付");
                break;
            case PAID:
                System.out.println("传统 switch：已支付，等待发货");
                break;
            case SHIPPED:
                System.out.println("传统 switch：已发货，运输中");
                break;
            default:
                System.out.println("传统 switch：其他状态");
        }

        // 箭头形式的 switch 表达式：分支有返回值，不会穿透
        String hint = switch (status) {
            case CREATED, PAID -> "用户侧：等待商家处理";
            case SHIPPED -> "用户侧：请留意物流信息";
            case COMPLETED -> "用户侧：交易完成，可评价";
            case CANCELLED -> "用户侧：订单已取消";
        };
        System.out.println("switch 表达式结果：" + hint + "（覆盖全部常量，不需要 default 也能编译）");
    }

    private static void demoLookup() {
        System.out.println("--- 查找与转换 ---");

        // valueOf 按「常量名」精确查找，名字写错直接抛异常
        OrderStatus paid = OrderStatus.valueOf("PAID");
        System.out.println("valueOf(\"PAID\") -> " + paid);

        try {
            OrderStatus.valueOf("paid");
        } catch (IllegalArgumentException e) {
            System.out.println("valueOf(\"paid\") 抛异常（大小写敏感）：" + e.getMessage());
        }

        try {
            OrderStatus.valueOf("UNKNOWN");
        } catch (IllegalArgumentException e) {
            System.out.println("valueOf(\"UNKNOWN\") 抛异常：" + e.getMessage());
        }

        // 按业务码查找：数据库 / 前端传来的通常是 code，而不是枚举名字
        System.out.println("ofCode(20) -> " + OrderStatus.ofCode(20));
        try {
            OrderStatus.ofCode(99);
        } catch (IllegalArgumentException e) {
            System.out.println("ofCode(99) 抛异常：" + e.getMessage());
        }

        // 大小写不敏感 + 找不到返回 null，适合处理外部输入
        System.out.println("ofNameOrNull(\"paid\") -> " + OrderStatus.ofNameOrNull("paid"));
        System.out.println("ofNameOrNull(\"nope\") -> " + OrderStatus.ofNameOrNull("nope"));
        System.out.println("实践：接口入参用 name 还是 code 要和前端约定清楚；内部一律用枚举，不要传字符串。");
    }

    private static void demoEnumMap() {
        System.out.println("--- EnumMap：key 只能是枚举，内部用数组实现 ---");

        List<OrderStatus> events = List.of(
                OrderStatus.CREATED,
                OrderStatus.PAID,
                OrderStatus.PAID,
                OrderStatus.SHIPPED,
                OrderStatus.CANCELLED
        );

        // EnumMap 的构造器需要显式传入枚举的 Class 对象，因为要按 ordinal 建数组
        EnumMap<OrderStatus, Integer> counter = new EnumMap<>(OrderStatus.class);
        for (OrderStatus event : events) {
            // merge：key 不存在时放 1，存在时用第三个参数合并旧值
            counter.merge(event, 1, Integer::sum);
        }
        for (Map.Entry<OrderStatus, Integer> entry : counter.entrySet()) {
            System.out.println("  " + entry.getKey().getDesc() + " 出现 " + entry.getValue() + " 次");
        }

        System.out.println("注意：即使 CREATED 只出现一次、COMPLETED 一次都没出现，输出顺序仍按枚举声明顺序。");
        System.out.println("性能：EnumMap 内部是数组（下标 = ordinal），没有哈希计算与冲突，比 HashMap 更快；");
        System.out.println("      代价是 key 只能是同一个枚举，不能放 null。");
    }

    private static void demoEnumSet() {
        System.out.println("--- EnumSet：位向量实现的集合 ---");

        EnumSet<OrderStatus> unfinished = EnumSet.of(OrderStatus.CREATED, OrderStatus.PAID, OrderStatus.SHIPPED);
        EnumSet<OrderStatus> finished = EnumSet.of(OrderStatus.COMPLETED, OrderStatus.CANCELLED);
        EnumSet<OrderStatus> all = EnumSet.allOf(OrderStatus.class);

        System.out.println("未完成：" + unfinished);
        System.out.println("已完成：" + finished);
        System.out.println("全部：" + all);

        // complementOf 求补集，正好是「未完成」那一组
        EnumSet<OrderStatus> complement = EnumSet.complementOf(finished);
        System.out.println("complementOf(已完成)：" + complement + "，是否等于未完成集合：" + complement.equals(unfinished));

        // range 是「声明顺序」上的区间，左右都闭
        EnumSet<OrderStatus> range = EnumSet.range(OrderStatus.CREATED, OrderStatus.SHIPPED);
        System.out.println("range(CREATED, SHIPPED)：" + range + "（按声明顺序取区间）");

        // 业务里常见：一组状态用于查询条件（IN (10,20,30)），用 EnumSet 表达最清楚
        System.out.println("生成 SQL 的 IN 条件可以用：unfinished.stream().map(OrderStatus::getCode).toList()");
        System.out.println("实际输出（阶段 5 会讲 Stream）：" + unfinished.stream().map(OrderStatus::getCode).toList());
        System.out.println("EnumSet 内部用 long 的位表示，65 个以内只占一个 long，非常省内存。");
    }

    private static void demoStateMachine() {
        System.out.println("--- 用枚举表达状态机 ---");
        for (OrderStatus from : OrderStatus.values()) {
            StringBuilder allowed = new StringBuilder();
            for (OrderStatus to : OrderStatus.values()) {
                if (from.canTransitTo(to)) {
                    allowed.append(to.getDesc()).append(' ');
                }
            }
            System.out.println("  " + from.getDesc() + " 可以流转到："
                    + (allowed.length() == 0 ? "（终态，不能流转）" : allowed.toString().trim()));
        }

        // 一个典型的错误用法：把规则写成 if-else，新增状态时到处都要改
        System.out.println("对比：把规则写在枚举里，新增状态时编译器会强制你补全 switch 分支；");
        System.out.println("      写在 Service 的 if-else 里，新增状态只能靠人肉搜索 + 记忆。");
    }
}
