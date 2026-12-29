package com.javastudy.stage02.objectmethod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 【本节目标】
 * 1. 彻底分清 == 与 equals：前者比「是不是同一个对象（地址）」，后者比「内容是否相等」。
 * 2. 通过实测理解 equals / hashCode 契约：只重写 equals 不重写 hashCode，HashSet 与 HashMap 会出错。
 * 3. 记住 Integer 缓存 -128~127 造成的 == 陷阱，并养成「包装类一律用 equals」的习惯。
 *
 * 【阅读顺序】
 * demoReferenceVsEquals -> demoStringAndWrapperEquals -> demoIntegerCache -> demoOnlyEquals ->
 * demoEqualsAndHashCode -> demoAsMapKey。
 *
 * 【观察点】
 * - 只重写 equals 的 BadPoint 放进 HashSet，size 是 2 而不是 1，而且 contains 返回 false。
 * - valueOf(127) == valueOf(127) 是 true，valueOf(128) == valueOf(128) 却是 false。
 */
public class EqualsHashCodeDemo {

    public static void run() {
        demoReferenceVsEquals();
        demoStringAndWrapperEquals();
        demoIntegerCache();
        demoOnlyEquals();
        demoEqualsAndHashCode();
        demoAsMapKey();
    }

    private static void demoReferenceVsEquals() {
        BadPoint p1 = new BadPoint(1, 2);
        BadPoint p2 = new BadPoint(1, 2);
        BadPoint p3 = p1;

        System.out.println("p1 == p2 -> " + (p1 == p2) + "（两个独立对象，地址不同）");
        System.out.println("p1 == p3 -> " + (p1 == p3) + "（同一个对象的两个引用）");
        System.out.println("p1.equals(p2) -> " + p1.equals(p2) + "（BadPoint 重写了 equals，比的是坐标）");

        // 没有重写 equals 的类，默认继承 Object.equals，等价于 ==（比地址）
        PlainObject a = new PlainObject(1);
        PlainObject b = new PlainObject(1);
        System.out.println("没重写 equals 的 PlainObject：a.equals(b) -> " + a.equals(b) + "（默认就是比地址）");
        System.out.println("与 JS 对比：JS 的 === 对对象也是比引用，所以这块直觉是对的；");
        System.out.println("          但 JS 的字符串 === 是比值，Java 的 String == 却是比地址，这才是要小心的地方。");
    }

    private static void demoStringAndWrapperEquals() {
        String s1 = "abc";
        String s2 = new String("abc");
        System.out.println("s1 == s2 -> " + (s1 == s2) + "（new 出来的对象在堆上，不是常量池那个）");
        System.out.println("s1.equals(s2) -> " + s1.equals(s2) + "（内容相同）");

        Integer i1 = 1000;
        Integer i2 = 1000;
        System.out.println("Integer(1000) == Integer(1000) -> " + (i1 == i2) + "（超出缓存区间，两个对象）");
        System.out.println("i1.equals(i2) -> " + i1.equals(i2) + "（包装类的 equals 比的是里面的值）");

        // 常用建议：比较包装类时，要么用 equals，要么先拆箱成基本类型再 ==
        int primitive1 = i1;
        int primitive2 = i2;
        System.out.println("拆箱后再比：(int) i1 == (int) i2 -> " + (primitive1 == primitive2));

        // 拆箱陷阱：null 的包装类参与算术或比较会 NPE
        Integer nullValue = null;
        try {
            System.out.println(nullValue == 0);
        } catch (NullPointerException e) {
            System.out.println("Integer null == 0 会触发拆箱，直接 NPE（所以判断要用 nullValue != null && nullValue == 0）");
        }
    }

    private static void demoIntegerCache() {
        // Integer.valueOf 在 -128 ~ 127 之间返回缓存中的同一个对象（这是 JVM 规范允许的优化，实际实现都这么干）
        Integer small1 = Integer.valueOf(127);
        Integer small2 = Integer.valueOf(127);
        System.out.println("valueOf(127) == valueOf(127) -> " + (small1 == small2) + "（命中缓存）");

        Integer big1 = Integer.valueOf(128);
        Integer big2 = Integer.valueOf(128);
        System.out.println("valueOf(128) == valueOf(128) -> " + (big1 == big2) + "（超出缓存，各自新建）");

        Integer negative1 = Integer.valueOf(-129);
        Integer negative2 = Integer.valueOf(-129);
        System.out.println("valueOf(-129) == valueOf(-129) -> " + (negative1 == negative2));

        // 自动装箱编译后就是 Integer.valueOf(...)，所以下面这段在 100 和 1000 上结果不同
        Integer auto1 = 100;
        Integer auto2 = 100;
        Integer auto3 = 1000;
        Integer auto4 = 1000;
        System.out.println("自动装箱 100 == 100 -> " + (auto1 == auto2) + "，1000 == 1000 -> " + (auto3 == auto4));
        System.out.println("结论：金额、ID 这类业务值经常超过 127，用 == 比较包装类迟早出事，统一用 equals。");
    }

    private static void demoOnlyEquals() {
        System.out.println("--- 只重写 equals 的后果 ---");
        Set<BadPoint> set = new HashSet<>();
        set.add(new BadPoint(1, 2));
        set.add(new BadPoint(1, 2));

        System.out.println("set.size() = " + set.size() + "（期望 1，实际 2：去重失败）");
        System.out.println("set.contains(new BadPoint(1, 2)) -> " + set.contains(new BadPoint(1, 2)) + "（期望 true，实际 false）");
        System.out.println("原因：HashSet 先用 hashCode 定位「桶」，两个对象默认 hashCode 不同（来自内存地址），");
        System.out.println("     被放进不同的桶，根本没机会执行 equals 比较，于是重复元素被当成两个。");

        System.out.println("--- 正确做法：equals + hashCode 一起重写 ---");
        Set<GoodPoint> goodSet = new HashSet<>();
        goodSet.add(new GoodPoint(1, 2));
        goodSet.add(new GoodPoint(1, 2));
        System.out.println("set.size() = " + goodSet.size() + "（去重成功）");
        System.out.println("contains -> " + goodSet.contains(new GoodPoint(1, 2)));
        System.out.println("remove(new GoodPoint(1,2)) -> " + goodSet.remove(new GoodPoint(1, 2)) + "，之后 size = " + goodSet.size());
    }

    private static void demoEqualsAndHashCode() {
        // 契约：equals 相等的两个对象，hashCode 必须相等；hashCode 相等，equals 不一定相等（哈希冲突）。
        GoodPoint p1 = new GoodPoint(1, 2);
        GoodPoint p2 = new GoodPoint(1, 2);
        GoodPoint p3 = new GoodPoint(2, 1);

        System.out.println("p1.equals(p2) -> " + p1.equals(p2) + "，p1.hashCode() == p2.hashCode() -> " + (p1.hashCode() == p2.hashCode()));
        System.out.println("p1.equals(p3) -> " + p1.equals(p3) + "，p1.hashCode() == p3.hashCode() -> " + (p1.hashCode() == p3.hashCode()));
        System.out.println("p1/p2 打印：" + p1 + "、" + p2 + "（重写了 toString 才有可读内容）");

        // 自反、对称、传递是 equals 必须满足的三条性质，Objects.equals 能顺便处理 null
        System.out.println("Objects.equals(null, p1) -> " + Objects.equals(null, p1) + "（不会 NPE）");
        System.out.println("提醒：重写 equals 时先写 this == o、再写 instanceof 判断、最后比字段，三步走最稳。");
    }

    private static void demoAsMapKey() {
        // HashMap 的 key 依赖 hashCode + equals：只重写 equals 会导致「同一个 key 存了两份」
        Map<BadPoint, String> badMap = new HashMap<>();
        badMap.put(new BadPoint(1, 2), "第一个值");
        badMap.put(new BadPoint(1, 2), "第二个值");
        System.out.println("BadPoint 作 key 的 Map 大小 = " + badMap.size() + "（期望 1，实际 2）");
        System.out.println("get(new BadPoint(1,2)) -> " + badMap.get(new BadPoint(1, 2)) + "（取不到，返回 null）");

        Map<GoodPoint, String> goodMap = new HashMap<>();
        goodMap.put(new GoodPoint(1, 2), "第一个值");
        goodMap.put(new GoodPoint(1, 2), "第二个值（覆盖了前一个）");
        System.out.println("GoodPoint 作 key 的 Map 大小 = " + goodMap.size());
        System.out.println("get(new GoodPoint(1,2)) -> " + goodMap.get(new GoodPoint(1, 2)));
        System.out.println("实践：把自己的类当 Map key / 放进 HashSet 时，必须同时重写 equals 与 hashCode，且不能再用可变字段参与计算。");
    }

    /**
     * 错误示范：只重写 equals，没有重写 hashCode。
     */
    static class BadPoint {
        private final int x;
        private final int y;

        BadPoint(int x, int y) {
            this.x = x;
            this.y = y;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true; // 同一个对象直接判等，省一次字段比较
            }
            if (!(o instanceof BadPoint other)) {
                return false; // 类型不对就 false，同时用模式匹配拿到 other
            }
            return x == other.x && y == other.y;
        }

        @Override
        public String toString() {
            return "BadPoint(" + x + "," + y + ")";
        }
    }

    /**
     * 正确示范：equals + hashCode 成套重写。
     */
    static class GoodPoint {
        private final int x;
        private final int y;

        GoodPoint(int x, int y) {
            this.x = x;
            this.y = y;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof GoodPoint other)) {
                return false;
            }
            return x == other.x && y == other.y;
        }

        @Override
        public int hashCode() {
            // Objects.hash 会按字段顺序算出哈希值，保证「equals 相等则 hashCode 必等」
            return Objects.hash(x, y);
        }

        @Override
        public String toString() {
            return "GoodPoint(" + x + "," + y + ")";
        }
    }

    /**
     * 什么方法都没重写的普通类，用来演示 Object 的默认行为。
     */
    static class PlainObject {
        private final int value;

        PlainObject(int value) {
            this.value = value;
        }

        public int getValue() {
            return value;
        }
    }
}
