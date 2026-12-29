package com.javastudy.stage03.collection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;

/**
 * 【本节目标】
 * 1. 建立第一张对照表：JS 的 Array ↔ Java 的 List（ArrayList 是默认选择）。
 * 2. 讲清 ArrayList（动态数组）与 LinkedList（双向链表）的底层结构差异和适用场景。
 * 3. 掌握增删改查，以及四种遍历方式的写法与取舍。
 * 4. 记住两个高频坑：Arrays.asList 返回「定长视图」，List.of 返回「完全不可变」。
 *
 * 【阅读顺序】
 * 1. {@link #arrayListBasics()}  增删改查
 * 2. {@link #arrayListVsLinkedList()}  两种实现的结构对比
 * 3. {@link #iterateWays()}  四种遍历
 * 4. {@link #fixedSizeTrap()}  Arrays.asList 与 List.of 的陷阱
 * 5. {@link #sortAndUtils()}  排序与 Collections 工具
 *
 * 【观察点】
 * - 注意 ArrayList 的 toString 会打印成 [a, b, c]，与 JS 数组的 console.log 很像，但它是真正的对象。
 * - 对不可变列表做修改会抛 UnsupportedOperationException，而不是静默失败。
 * - JS 的数组同时承担「列表 + 队列 + 定长结构」三职，Java 把它们拆成了 ArrayList / LinkedList / 数组。
 */
public class ListDemo {

    public static void run() {
        arrayListBasics();
        arrayListVsLinkedList();
        iterateWays();
        fixedSizeTrap();
        sortAndUtils();
    }

    /** 增删改查：ArrayList 是「绝大多数场景的默认选择」，非并发、允许重复、允许 null。 */
    private static void arrayListBasics() {
        System.out.println("---- 1. ArrayList 增删改查 ----");

        List<String> langs = new ArrayList<>();
        langs.add("Java");
        langs.add("Kotlin");
        langs.add(1, "Go");          // 按下标插入，后面的元素整体后移
        langs.addAll(List.of("Rust", "Python"));
        System.out.println("初始化后 = " + langs + "，size = " + langs.size());

        System.out.println("get(0) = " + langs.get(0) + "  -> JS 里是 langs[0]");
        System.out.println("indexOf(\"Go\") = " + langs.indexOf("Go"));
        System.out.println("contains(\"Java\") = " + langs.contains("Java"));

        langs.set(0, "Java 21");      // 改
        System.out.println("set(0, \"Java 21\") 后 = " + langs);

        String removed = langs.remove(1);      // 按下标删，返回被删元素
        System.out.println("remove(1) 删掉了 = " + removed + "，剩 = " + langs);
        boolean removedByValue = langs.remove("Rust"); // 按值删，返回 boolean
        System.out.println("remove(\"Rust\") 返回 = " + removedByValue + "，剩 = " + langs);

        System.out.println("isEmpty() = " + langs.isEmpty() + "，clear 前 size = " + langs.size());
        langs.clear();
        System.out.println("clear 后 isEmpty() = " + langs.isEmpty());

        // 坑 1：List<Integer> 调 remove(1) 是按「下标」删，不是删元素 1
        List<Integer> nums = new ArrayList<>(List.of(10, 20, 30));
        nums.remove(1);
        System.out.println("List<Integer> remove(1) 删的是下标 1 -> " + nums + "（要删元素 1 得写 remove(Integer.valueOf(1))）");

        // 坑 2：Collections 的 subList 是「视图」，改它会反写原列表
        List<String> all = new ArrayList<>(List.of("a", "b", "c", "d"));
        List<String> view = all.subList(1, 3);
        view.set(0, "B");
        System.out.println("subList 视图被改后，原列表 = " + all + "  -> 视图与原列表共享数据");

        // 初始化时给个预估容量，能减少扩容次数
        List<String> preSized = new ArrayList<>(1000);
        System.out.println("new ArrayList<>(1000) 预分配容量，避免反复扩容（默认容量 10，扩容 1.5 倍）");
    }

    /**
     * ArrayList：底层 Object[] 数组，随机访问 O(1)，中间插入/删除 O(n)（要整体搬移）。
     * LinkedList：底层双向链表，按下标访问 O(n)，头尾插入/删除 O(1)。
     * 实际工程里 99% 用 ArrayList：CPU 缓存友好，链表节点的指针开销常常更亏。
     */
    private static void arrayListVsLinkedList() {
        System.out.println("\n---- 2. ArrayList 与 LinkedList 的底层差异 ----");

        List<Integer> arrayList = new ArrayList<>();
        LinkedList<Integer> linkedList = new LinkedList<>();

        for (int i = 1; i <= 5; i++) {
            arrayList.add(i);
            linkedList.add(i);
        }
        System.out.println("ArrayList  = " + arrayList + "（内部连续数组）");
        System.out.println("LinkedList = " + linkedList + "（内部 Node 双向链表）");

        // LinkedList 额外实现了 Deque，可以当栈/队列用；ArrayList 没有这些语义
        linkedList.addFirst(0);
        linkedList.addLast(6);
        System.out.println("LinkedList 专有方法 addFirst/addLast -> " + linkedList);
        System.out.println("peekFirst = " + linkedList.peekFirst() + "，pollLast = " + linkedList.pollLast()
                + "，之后 = " + linkedList);
        // LinkedList 实现了 Deque，push 相当于 addFirst（返回 void），pop 相当于 removeFirst
        linkedList.push(99);
        Integer popped = linkedList.pop();
        System.out.println("当栈用：push(99) 后 pop() = " + popped + " -> 回到 " + linkedList);

        System.out.println("+--------------+--------------------------+---------------------------+");
        System.out.println("| 操作         | ArrayList                | LinkedList                |");
        System.out.println("+--------------+--------------------------+---------------------------+");
        System.out.println("| 按下标访问   | O(1)，直接算地址         | O(n)，从头/尾遍历         |");
        System.out.println("| 尾部追加     | 均摊 O(1)，满了扩容 1.5x | O(1)                      |");
        System.out.println("| 中间插入删除 | O(n)，要搬移元素         | O(n) 定位 + O(1) 改指针   |");
        System.out.println("| 内存         | 连续数组，可能预留空位   | 每元素多两个指针          |");
        System.out.println("| 推荐场景     | 查询为主（默认选它）     | 频繁头尾增删、当队列用    |");
        System.out.println("+--------------+--------------------------+---------------------------+");
        System.out.println("注意：LinkedList 的「中间插入 O(1)」只在已经拿到节点时成立，按 index 插入仍是 O(n)");
    }

    /** 四种遍历：普通 for / 增强 for / 迭代器 / forEach（Lambda，阶段 5 细讲，这里先会用）。 */
    private static void iterateWays() {
        System.out.println("\n---- 3. 四种遍历方式 ----");

        List<String> list = new ArrayList<>(List.of("A", "B", "C"));

        // 1) 普通 for：只有需要下标时才用
        StringBuilder byIndex = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            byIndex.append(i).append(':').append(list.get(i)).append(' ');
        }
        System.out.println("普通 for   -> " + byIndex.toString().trim());

        // 2) 增强 for（for-each）：本质是迭代器语法糖，最常用
        StringBuilder byEach = new StringBuilder();
        for (String s : list) {
            byEach.append(s).append(' ');
        }
        System.out.println("增强 for   -> " + byEach.toString().trim());

        // 3) 显式迭代器：需要在遍历中删除元素时必须用它
        StringBuilder byIterator = new StringBuilder();
        Iterator<String> it = list.iterator();
        while (it.hasNext()) {
            byIterator.append(it.next()).append(' ');
        }
        System.out.println("迭代器     -> " + byIterator.toString().trim());

        // 4) forEach + Lambda：只读遍历最短
        StringBuilder byLambda = new StringBuilder();
        list.forEach(s -> byLambda.append(s).append(' '));
        System.out.println("forEach    -> " + byLambda.toString().trim());

        // ListIterator 支持双向遍历与「边遍历边改」，是 List 独有的
        ListIterator<String> listIterator = list.listIterator(list.size());
        StringBuilder reverse = new StringBuilder();
        while (listIterator.hasPrevious()) {
            reverse.append(listIterator.previous());
        }
        System.out.println("ListIterator 反向 -> " + reverse);

        System.out.println("选择建议：只读用增强 for 或 forEach；要下标用普通 for；要边遍历边删用显式迭代器");
    }

    /**
     * 两个高频坑：
     * Arrays.asList(...) 返回 Arrays 内部的定长 List，底层还是那个数组，add/remove 会抛异常；
     * List.of(...) 返回完全不可变的实现，连 set 都不允许，且不接受 null。
     */
    private static void fixedSizeTrap() {
        System.out.println("\n---- 4. Arrays.asList 与 List.of 的陷阱 ----");

        List<String> fixed = Arrays.asList("x", "y", "z");
        System.out.println("Arrays.asList 结果 = " + fixed + "，size 固定 = " + fixed.size());
        fixed.set(0, "X");
        System.out.println("set 是允许的（它直接写回原数组）= " + fixed);

        try {
            fixed.add("w");
        } catch (UnsupportedOperationException ex) {
            System.out.println("add 抛 UnsupportedOperationException  -> 定长视图，不是真的可变列表");
        }
        try {
            fixed.remove(0);
        } catch (UnsupportedOperationException ex) {
            System.out.println("remove 同样抛 UnsupportedOperationException");
        }

        // 想要可变列表：外面再包一层 ArrayList 做拷贝
        List<String> mutableCopy = new ArrayList<>(Arrays.asList("x", "y", "z"));
        mutableCopy.add("w");
        System.out.println("new ArrayList<>(Arrays.asList(...)) 就可以增删 -> " + mutableCopy);

        // 反之，List.of 完全不可变，连 set 都不行
        List<String> immutable = List.of("a", "b");
        try {
            immutable.set(0, "A");
        } catch (UnsupportedOperationException ex) {
            System.out.println("List.of 的 set 也抛 UnsupportedOperationException  -> 真正的不可变");
        }
        try {
            List.of("a", null);
        } catch (NullPointerException ex) {
            System.out.println("List.of 不允许 null 元素 -> NullPointerException");
        }

        System.out.println("对照 JS：[1,2,3] 永远可变，没有「不可变视图」这种东西；");
        System.out.println("Java 里「返回不可变集合」是常见防御手段：调用方改不动，就不会污染你的内部状态");
    }

    /** 排序与工具方法：Collections.sort / List.sort / 自然序与自定义 Comparator。 */
    private static void sortAndUtils() {
        System.out.println("\n---- 5. 排序与 Collections 工具 ----");

        List<String> names = new ArrayList<>(List.of("Tom", "alice", "Bob", "dave"));
        Collections.sort(names);
        System.out.println("Collections.sort 默认字典序（大写在前）= " + names);

        names.sort(String.CASE_INSENSITIVE_ORDER);
        System.out.println("String.CASE_INSENSITIVE_ORDER = " + names);

        names.sort((a, b) -> b.length() - a.length());
        System.out.println("按长度倒序 = " + names);

        List<Integer> numbers = new ArrayList<>(List.of(5, 3, 9, 1));
        Collections.sort(numbers);
        System.out.println("数字升序 = " + numbers + "，最大值 = " + Collections.max(numbers)
                + "，最小值 = " + Collections.min(numbers));
        Collections.reverse(numbers);
        System.out.println("Collections.reverse = " + numbers);
        System.out.println("Collections.frequency 统计出现次数 = " + Collections.frequency(numbers, 5));

        List<Integer> unmodifiable = Collections.unmodifiableList(numbers);
        try {
            unmodifiable.add(0);
        } catch (UnsupportedOperationException ex) {
            System.out.println("Collections.unmodifiableList 包裹后不可修改（原列表改动仍会反映过来）");
        }

        System.out.println("注意：排序会就地修改列表本身，而不是返回新列表（和 JS 的 sort 一样会改原数组）");
    }
}
