package com.javastudy.stage03.collection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 【本节目标】
 * 1. 看清 for-each 只是迭代器的语法糖（编译后就是 hasNext/next）。
 * 2. 复现「遍历中删除元素」触发的 ConcurrentModificationException，并解释 modCount 是怎么发现问题的。
 * 3. 掌握正确写法：iterator.remove()（以及 JDK 8+ 的 removeIf）。
 * 4. 理解 fail-fast：它只是「尽力发现」，不是并发安全保证。
 *
 * 【阅读顺序】
 * 1. {@link #iteratorBasics()}   手写迭代器遍历
 * 2. {@link #forEachSugar()}    for-each 的本质
 * 3. {@link #cmeDemo()}         遍历中删除 -> CME
 * 4. {@link #correctRemove()}   三种正确写法
 * 5. {@link #failFast()}        fail-fast 的含义与误区
 *
 * 【观察点】
 * - 异常信息里会写 "expected modCount: 5, actual: 4"，这就是源码里检查的两个字段。
 * - JS 里用 for...of 时删元素也很危险，但 JS 不报错、只是静默跳过元素——Java 至少会大声报错。
 */
public class IteratorDemo {

    public static void run() {
        iteratorBasics();
        forEachSugar();
        cmeDemo();
        correctRemove();
        failFast();
    }

    /** 迭代器三件套：hasNext 判断还有没有、next 取出并前进、remove 删掉刚取出的那个。 */
    private static void iteratorBasics() {
        System.out.println("---- 1. 迭代器基本用法 ----");

        List<String> list = new ArrayList<>(Arrays.asList("A", "B", "C"));

        Iterator<String> it = list.iterator();
        while (it.hasNext()) {
            String current = it.next();
            System.out.println("  next() = " + current + "，游标现在停在它后面");
        }

        // 迭代器是一次性的，走完就结束；想再遍历必须重新 iterator()
        System.out.println("再调一次 hasNext() = " + it.hasNext() + "  -> 已经到末尾");

        // 迭代器只支持 remove（删当前元素），不支持 add
        Iterator<String> second = list.iterator();
        while (second.hasNext()) {
            if ("B".equals(second.next())) {
                second.remove();
            }
        }
        System.out.println("用 iterator.remove() 删掉 B 后 = " + list);

        // 注意：next() 之前不能 remove()，会抛 IllegalStateException
        Iterator<String> third = list.iterator();
        try {
            third.remove();
        } catch (IllegalStateException ex) {
            System.out.println("next() 之前调用 remove() -> IllegalStateException");
        }

        System.out.println("对照 JS：Array.prototype[Symbol.iterator] 也是迭代器协议（next() 返回 {value, done}），");
        System.out.println("但 JS 没有 remove，Java 的迭代器把「安全删除」做成了协议的一部分");
    }

    /** for-each 是编译器语法糖：反编译后就是 Iterator + while(hasNext) { next() }。 */
    private static void forEachSugar() {
        System.out.println("\n---- 2. for-each 的本质 ----");

        List<Integer> numbers = new ArrayList<>(List.of(1, 2, 3));

        System.out.println("写法一（增强 for）：for (Integer n : numbers) { ... }");
        for (Integer n : numbers) {
            System.out.println("  n = " + n);
        }
        System.out.println("写法二（等价的手写迭代器）：");
        for (Iterator<Integer> it = numbers.iterator(); it.hasNext(); ) {
            System.out.println("  n = " + it.next());
        }
        System.out.println("两者编译后的字节码几乎一样，所以「增强 for 里删元素」和「迭代器里乱删」是同一个问题");

        // 数组的增强 for 编译后是普通下标循环，不存在快速失败问题
        int[] array = {1, 2, 3};
        int sum = 0;
        for (int value : array) {
            sum += value;
        }
        System.out.println("数组的增强 for 走的是下标，sum = " + sum + "（数组没有 modCount 检查）");
    }

    /**
     * ArrayList 内部有 modCount 记录「结构性修改次数」。
     * 迭代器创建时把当时的 modCount 存进 expectedModCount，
     * 每次 next() 都检查两者是否一致 —— 不一致就抛 CME。
     * 直接 list.remove() 只加了 modCount，没同步 expectedModCount，于是被发现。
     */
    private static void cmeDemo() {
        System.out.println("\n---- 3. 遍历中删除 -> ConcurrentModificationException ----");

        List<String> list = new ArrayList<>(Arrays.asList("A", "B", "C", "D"));

        try {
            for (String item : list) {
                if ("B".equals(item)) {
                    list.remove(item);   // 错误写法：改的是集合，不是迭代器
                }
            }
        } catch (ConcurrentModificationException ex) {
            System.out.println("捕获到 ConcurrentModificationException: " + ex.getMessage());
            System.out.println("含义：expected modCount 与 modCount 不一致，说明集合在迭代器背后被改过");
        }
        System.out.println("此时 list = " + list + "  -> 元素其实已经被删掉了，异常是「事后发现」");

        // 有意思的是：删最后一个元素时可能不报错（因为下次 hasNext 直接返回 false，没机会检查）
        List<String> tail = new ArrayList<>(Arrays.asList("A", "B", "C"));
        try {
            for (String item : tail) {
                if ("C".equals(item)) {
                    tail.remove(item);
                }
            }
            System.out.println("删最后一个元素时没抛异常，结果 = " + tail + "  -> 侥幸！不能依赖这种写法");
        } catch (ConcurrentModificationException ex) {
            System.out.println("删最后一个元素也抛了异常");
        }

        // Map 的遍历同样如此
        Map<String, Integer> map = new HashMap<>(Map.of("a", 1, "b", 2));
        try {
            for (String key : map.keySet()) {
                if ("a".equals(key)) {
                    map.remove(key);
                }
            }
        } catch (ConcurrentModificationException ex) {
            System.out.println("遍历 keySet 时 map.remove 同样抛 CME");
        }
        System.out.println("Map 现在的值 = " + map);

        System.out.println("坑：for (int i = 0; i < list.size(); i++) 这种下标循环不会抛 CME，");
        System.out.println("但 remove 之后后面的元素会整体前移，导致「漏掉一个元素」——只是不报错，更危险");
        List<String> skip = new ArrayList<>(Arrays.asList("A", "B", "B", "C"));
        for (int i = 0; i < skip.size(); i++) {
            if ("B".equals(skip.get(i))) {
                skip.remove(i);
            }
        }
        System.out.println("下标循环删两个连续 B 的结果 = " + skip + "  -> 第二个 B 被漏掉了");
    }

    /** 正确的三种写法：iterator.remove、removeIf、收集后再统一删。 */
    private static void correctRemove() {
        System.out.println("\n---- 4. 正确删除的三种写法 ----");

        // 写法一：迭代器 remove（最通用，老代码常见）
        List<String> byIterator = new ArrayList<>(Arrays.asList("A", "B", "C", "D"));
        Iterator<String> it = byIterator.iterator();
        while (it.hasNext()) {
            if ("B".equals(it.next())) {
                it.remove();   // 同步更新 expectedModCount，不会抛 CME
            }
        }
        System.out.println("iterator.remove()      -> " + byIterator);

        // 写法二：removeIf（JDK 8+，推荐，内部就是迭代器实现，一行搞定）
        List<String> byRemoveIf = new ArrayList<>(Arrays.asList("A", "B", "C", "D"));
        byRemoveIf.removeIf("B"::equals);
        System.out.println("removeIf               -> " + byRemoveIf);

        // 写法三：倒序下标删除，避免元素前移导致的漏删
        List<String> byReverse = new ArrayList<>(Arrays.asList("A", "B", "B", "C"));
        for (int i = byReverse.size() - 1; i >= 0; i--) {
            if ("B".equals(byReverse.get(i))) {
                byReverse.remove(i);
            }
        }
        System.out.println("倒序下标删除           -> " + byReverse);

        // Map 删除用 entrySet 的迭代器，或 JDK 8+ 的 removeIf / computeIfPresent
        Map<String, Integer> map = new HashMap<>(Map.of("a", 1, "b", 2, "c", 3));
        Iterator<Map.Entry<String, Integer>> entryIt = map.entrySet().iterator();
        while (entryIt.hasNext()) {
            Map.Entry<String, Integer> entry = entryIt.next();
            if (entry.getValue() > 1) {
                entryIt.remove();
            }
        }
        System.out.println("Map 用 entrySet 迭代器删除 -> " + map);

        System.out.println("选择：新代码优先 removeIf；需要复杂条件或改值时才手写迭代器");
    }

    /**
     * fail-fast 是「快速失败」而不是「并发安全」：
     * 它靠 modCount 尽力检查，检查不到也不保证；多线程下真正该用并发容器。
     */
    private static void failFast() {
        System.out.println("\n---- 5. fail-fast 的正确理解 ----");

        System.out.println("1) 它只是 modCount != expectedModCount 时抛异常，属于「尽力检测」，不是锁");
        System.out.println("2) ArrayList / HashMap 都是 fail-fast；ConcurrentHashMap / CopyOnWriteArrayList 是 fail-safe 的");
        System.out.println("3) 多线程同时改同一个 ArrayList，可能抛 CME，也可能不抛却丢掉数据 —— 都不可接受");
        System.out.println("4) 真正的并发场景请换并发容器，详见阶段 4 的集合章节");

        // fail-safe 的小演示：先拷贝一份再遍历，就不会受原集合影响
        List<String> original = new ArrayList<>(Arrays.asList("x", "y", "z"));
        List<String> snapshot = new ArrayList<>(original);
        for (String item : snapshot) {
            if ("y".equals(item)) {
                original.remove(item);
            }
        }
        System.out.println("用快照遍历、改原集合 = " + original + "  -> 不抛异常，因为遍历的是副本");
        System.out.println("代价：拷贝一份 O(n) 内存与时间，鱼与熊掌不可兼得");
    }
}
