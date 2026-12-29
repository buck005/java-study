package com.javastudy.stage03.collection;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 【本节目标】
 * 1. 分清 HashSet / LinkedHashSet / TreeSet 的差别：去重、保序、排序。
 * 2. 彻底理解 HashSet 去重为什么依赖 equals + hashCode（只重写一个是无效的）。
 * 3. 掌握 TreeSet 的两种排序方式：元素实现 Comparable，或构造时传 Comparator。
 * 4. 会用 Set 做列表去重，并知道「去重后顺序怎么办」。
 *
 * 【阅读顺序】
 * 1. {@link #hashSetDedupe()}   HashSet 基础去重
 * 2. {@link #equalsHashCode()}  为什么必须同时正确实现两个方法
 * 3. {@link #linkedHashSet()}   保序版本
 * 4. {@link #treeSet()}        排序版本（Comparable 与 Comparator）
 * 5. {@link #dedupeList()}      业务里的去重套路
 *
 * 【观察点】
 * - 注意 TreeSet 判断「重复」用的是 compareTo == 0，而不是 equals，容易埋坑。
 * - JS 的 Set 用 SameValueZero 判等（对象永远不相等），Java 用 equals/hashCode，可控性更强。
 */
public class SetDemo {

    public static void run() {
        hashSetDedupe();
        equalsHashCode();
        linkedHashSet();
        treeSet();
        dedupeList();
    }

    /** HashSet 底层就是一个 HashMap 的 key 集合（value 是共享的占位对象），所以去重规则完全一样。 */
    private static void hashSetDedupe() {
        System.out.println("---- 1. HashSet 去重 ----");

        Set<String> set = new HashSet<>();
        System.out.println("add(\"Java\") 第一次 = " + set.add("Java") + "  -> 返回 true 表示真的加进去了");
        System.out.println("add(\"Java\") 第二次 = " + set.add("Java") + "  -> 返回 false 表示已存在");
        set.add("Go");
        set.add("Kotlin");
        System.out.println("集合内容 = " + set + "，size = " + set.size());
        System.out.println("HashSet 的打印顺序由哈希值决定，不保证与插入顺序一致，也不要依赖它");

        System.out.println("contains(\"Go\") = " + set.contains("Go") + "  -> O(1) 查找，比 List 的 O(n) 快得多");
        System.out.println("remove(\"Go\") = " + set.remove("Go") + "，之后 = " + set);

        // 空值：HashSet 允许一个 null，TreeSet 不允许（要比较，null 无法比较）
        Set<String> withNull = new HashSet<>();
        withNull.add(null);
        System.out.println("HashSet 允许一个 null 元素 = " + withNull);

        System.out.println("HashSet 的典型用途：去重、判重（已读消息、已点赞用户、URL 去重爬虫）");
    }

    /**
     * 去重的两步：先比 hashCode 找到桶，再用 equals 确认。
     * 只重写 equals → hashCode 不同，落到不同桶，永远比不到一起；
     * 只重写 hashCode → 落到同一桶，但 equals 用的是 Object 的引用比较，仍然不相等。
     */
    private static void equalsHashCode() {
        System.out.println("\n---- 2. 为什么 equals 与 hashCode 必须成对重写 ----");

        Set<Person> good = new HashSet<>();
        good.add(new Person("张三", 28));
        good.add(new Person("张三", 28));
        System.out.println("重写了 equals+hashCode，两个内容相同的对象 -> size = " + good.size() + "（成功去重）");

        Set<NoEquals> bad = new HashSet<>();
        bad.add(new NoEquals("李四", 30));
        bad.add(new NoEquals("李四", 30));
        System.out.println("没重写任何方法 -> size = " + bad.size() + "（没去重，因为地址不同）");

        Set<OnlyEquals> onlyEquals = new HashSet<>();
        onlyEquals.add(new OnlyEquals("王五"));
        onlyEquals.add(new OnlyEquals("王五"));
        System.out.println("只重写 equals 没重写 hashCode -> size = " + onlyEquals.size() + "（也没去重！）");

        Set<OnlyHashCode> onlyHashCode = new HashSet<>();
        onlyHashCode.add(new OnlyHashCode("赵六"));
        onlyHashCode.add(new OnlyHashCode("赵六"));
        System.out.println("只重写 hashCode 没重写 equals -> size = " + onlyHashCode.size() + "（还是没去重）");

        System.out.println("结论：去重 = hashCode 决定去哪个桶 + equals 决定桶内是否同一个元素，缺一不可");
        System.out.println("提醒：作为 key 的对象一旦加入集合后修改了参与 hashCode 的字段，就再也找不回来了");
    }

    /** LinkedHashSet 在 HashSet 基础上多维护一条双向链表记录插入顺序，代价是略多一点内存。 */
    private static void linkedHashSet() {
        System.out.println("\n---- 3. LinkedHashSet 保持插入顺序 ----");

        Set<String> hashSet = new HashSet<>(List.of("banana", "apple", "cherry"));
        Set<String> linkedHashSet = new LinkedHashSet<>(List.of("banana", "apple", "cherry"));
        System.out.println("HashSet       = " + hashSet + "  -> 顺序由哈希决定，看着像乱序");
        System.out.println("LinkedHashSet = " + linkedHashSet + "  -> 严格保持插入顺序");

        linkedHashSet.add("banana"); // 重复元素不会改变原有位置
        System.out.println("重复 add 后 = " + linkedHashSet + "，size 仍是 " + linkedHashSet.size());

        System.out.println("选择：既要 O(1) 判重又要稳定顺序（比如最近浏览记录去重）就用 LinkedHashSet");
    }

    /**
     * TreeSet 底层是 TreeMap（红黑树），元素必须可比较：
     * 要么元素实现 Comparable（自然序），要么构造时传 Comparator。
     */
    private static void treeSet() {
        System.out.println("\n---- 4. TreeSet 排序 ----");

        // 方式一：元素实现 Comparable<Student>
        Set<Student> byAge = new TreeSet<>();
        byAge.add(new Student("张三", 20));
        byAge.add(new Student("李四", 18));
        byAge.add(new Student("王五", 22));
        byAge.add(new Student("张三", 20)); // compareTo 返回 0，被视为重复
        System.out.println("自然序（按年龄） = " + byAge + "，size = " + byAge.size());

        // 方式二：传 Comparator，此时元素本身不必实现 Comparable
        Comparator<String> lengthThenName = Comparator.comparingInt(String::length)
                .thenComparing(Comparator.<String>naturalOrder());
        Set<String> byLengthThenName = new TreeSet<>(lengthThenName);
        byLengthThenName.addAll(List.of("bb", "a", "ccc", "aa", "b"));
        System.out.println("按长度再按字典序 = " + byLengthThenName);

        // 前端常见需求：取 Top N、取区间。TreeSet 有 first/last/headSet/tailSet
        TreeSet<Integer> scores = new TreeSet<>(List.of(88, 59, 92, 76, 100));
        System.out.println("成绩升序 = " + scores);
        System.out.println("first = " + scores.first() + "，last = " + scores.last());
        System.out.println("headSet(80) 低于 80 的 = " + scores.headSet(80) + "（左闭右开）");
        System.out.println("tailSet(80) 不低于 80 的 = " + scores.tailSet(80));
        System.out.println("ceiling(70) 大于等于 70 的最小值 = " + scores.ceiling(70)
                + "，floor(90) 小于等于 90 的最大值 = " + scores.floor(90));

        // 坑：TreeSet 用 compareTo 判重，与 equals 无关
        Set<String> caseInsensitive = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        caseInsensitive.add("Java");
        caseInsensitive.add("JAVA");
        System.out.println("忽略大小写的 TreeSet，加入 Java 和 JAVA 后 size = " + caseInsensitive.size()
                + " -> compareTo 认为相等，与 equals 的结果不一致");

        try {
            Set<Object> mixed = new TreeSet<>();
            mixed.add("a");
            mixed.add(1);
        } catch (ClassCastException ex) {
            System.out.println("往 TreeSet 加不可比较的混合类型 -> ClassCastException");
        }
    }

    /** 业务里的去重套路：List 去重、去重但保序、去重并统计。 */
    private static void dedupeList() {
        System.out.println("\n---- 5. 列表去重的三种写法 ----");

        List<String> raw = List.of("apple", "banana", "apple", "cherry", "banana");

        // 写法一：只要去重，不要求顺序
        Set<String> uniqSet = new HashSet<>(raw);
        System.out.println("new HashSet<>(list) 去重（无序）= " + uniqSet);

        // 写法二：去重且保持首次出现的顺序（最常用）
        Set<String> ordered = new LinkedHashSet<>(raw);
        System.out.println("new LinkedHashSet<>(list) 去重保序 = " + ordered);

        // 写法三：去重并排序
        Set<String> sorted = new TreeSet<>(raw);
        System.out.println("new TreeSet<>(list) 去重并排序 = " + sorted);

        // 去重后还需要按下标访问时，再转回 List
        List<String> backToList = List.copyOf(ordered);
        System.out.println("List.copyOf(set) 转回不可变列表 = " + backToList);

        System.out.println("注意：List.copyOf 返回的是不可变列表，要改就 new ArrayList<>(set)");
    }

    // ---------------- 下面几个类用来演示 equals / hashCode 的各种组合 ----------------

    /** 正确示范：equals 与 hashCode 都用同样的字段，满足「equals 相等则 hashCode 必等」的契约。 */
    static final class Person {
        private final String name;
        private final int age;

        Person(String name, int age) {
            this.name = name;
            this.age = age;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            // 类型不同直接 false；用 instanceof 兼容子类
            if (!(o instanceof Person person)) {
                return false;
            }
            return age == person.age && name.equals(person.name);
        }

        @Override
        public int hashCode() {
            // 用同样的字段计算哈希，Objects.hash 是最省事的写法
            return java.util.Objects.hash(name, age);
        }

        @Override
        public String toString() {
            return name + "(" + age + ")";
        }
    }

    /** 反例：什么都不重写，用的是 Object 的「地址比较 + 地址哈希」。 */
    static final class NoEquals {
        private final String name;
        private final int age;

        NoEquals(String name, int age) {
            this.name = name;
            this.age = age;
        }

        @Override
        public String toString() {
            return name + "(" + age + ")";
        }
    }

    /** 反例：只重写 equals。内容相同的两个对象 hashCode 不同，落在不同桶里。 */
    static final class OnlyEquals {
        private final String name;

        OnlyEquals(String name) {
            this.name = name;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof OnlyEquals other && name.equals(other.name);
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** 反例：只重写 hashCode。哈希相同（同桶），但 equals 仍按地址比，依然不相等。 */
    static final class OnlyHashCode {
        private final String name;

        OnlyHashCode(String name) {
            this.name = name;
        }

        @Override
        public int hashCode() {
            return name.hashCode();
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** 实现 Comparable 后就能直接放进 TreeSet / 用 Collections.sort 排序。 */
    static final class Student implements Comparable<Student> {
        private final String name;
        private final int age;

        Student(String name, int age) {
            this.name = name;
            this.age = age;
        }

        @Override
        public int compareTo(Student other) {
            // 先按年龄；年龄相同再按姓名，避免「看起来不同却判为重复」
            int byAge = Integer.compare(this.age, other.age);
            return byAge != 0 ? byAge : this.name.compareTo(other.name);
        }

        @Override
        public String toString() {
            return name + "(" + age + ")";
        }
    }
}
