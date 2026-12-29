package com.javastudy.stage03.collection;

import java.util.ArrayList;
import java.util.List;

/**
 * 【本节目标】
 * 1. 用打表（打印中间值）的方式看清 HashMap 的一次 put 到底做了什么：
 *    哈希扰动 -> 用 (n-1) & hash 定位桶 -> 桶内链表比对 -> 超过阈值扩容。
 * 2. 理解为什么容量必须是 2 的幂、为什么扩容是「翻倍后把一半链表搬走」。
 * 3. 知道链表什么时候会变成红黑树。
 *
 * 【阅读顺序】
 * 1. {@link #hashSpread()}   扰动函数
 * 2. {@link #bucketIndex()}  (n-1) & hash 定位桶
 * 3. {@link #collision()}    碰撞与链表
 * 4. {@link #resize()}       扩容全过程（用自定义简化版 HashMap 打表）
 * 5. {@link #treeifyRule()}  树化规则
 * 6. {@link #summary()}      put 流程小结
 *
 * 【观察点】
 * - 这里**不使用反射**读 JDK 的 HashMap 私有字段：JDK 21 下访问 java.util.HashMap 的
 *   capacity/threshold 需要启动参数 --add-opens，依赖它会让示例在别人的机器上直接失败。
 *   所以用一个「结构与 JDK 一致但打印全部中间量」的 {@link SimpleHashMap} 来观察行为。
 * - 所有打表用的都是整数 key，输出完全可复现。
 *
 * 【与 JS 的对照】
 * JS 的 Map 是哈希表实现，但你看不到桶、不知道扩容时机，也没有链表/红黑树的细节；
 * Java 把「容量、阈值、扩容、树化」都写进文档，面试和排查内存问题时都要用。
 */
public class HashMapPrincipleDemo {

    public static void run() {
        hashSpread();
        bucketIndex();
        collision();
        resize();
        treeifyRule();
        summary();
    }

    /** 第一步：hashCode 再「扰动」一次。目的是让高位也参与低位运算，减少碰撞。 */
    private static void hashSpread() {
        System.out.println("---- 1. 哈希扰动：h ^ (h >>> 16) ----");

        String[] keys = {"hello", "java", "hashMap"};
        System.out.println("key        hashCode(h)      h>>>16        扰动后 h^(h>>>16)");
        for (String key : keys) {
            int h = key.hashCode();
            System.out.printf("%-10s %-16d %-14d %d%n", key, h, h >>> 16, h ^ (h >>> 16));
        }
        System.out.println("扰动的原因：定位桶只用到 hash 的低几位（(n-1)&hash），");
        System.out.println("如果 hashCode 的高位信息完全被丢弃，很多 key 会挤在同一批桶里");
        System.out.println("一次异或把高 16 位混进低 16 位，成本极低，效果明显");

        // 经典碰撞案例：两个不同的字符串 hashCode 完全相同
        System.out.println("\"Aa\".hashCode() = " + "Aa".hashCode() + "，\"BB\".hashCode() = " + "BB".hashCode()
                + " -> 相等，必然落在同一个桶，只能靠 equals 区分");
    }

    /** 第二步：index = (n - 1) & hash。因为容量是 2 的幂，(n-1) 是低位全 1 的掩码，等价于 hash % n 但更快。 */
    private static void bucketIndex() {
        System.out.println("\n---- 2. (n-1) & hash 定位桶（n = 16）----");

        int capacity = 16;
        int mask = capacity - 1;
        System.out.println("容量 16，掩码 n-1 = " + mask + "（二进制 " + Integer.toBinaryString(mask) + "）");
        int[] hashes = {1, 17, 33, 14, 30, 255};
        System.out.println("hash    二进制         hash % 16   (n-1)&hash  结论");
        for (int hash : hashes) {
            System.out.printf("%-7d %-14s %-10d %-12d %s%n",
                    hash,
                    Integer.toBinaryString(hash),
                    hash % capacity,
                    hash & mask,
                    (hash % capacity == (hash & mask) ? "结果相同" : "不同"));
        }
        System.out.println("结论：只要 n 是 2 的幂，(n-1)&hash 恒等于 hash % n，但位运算快得多");
        System.out.println("这就是「HashMap 容量必须是 2 的幂」的根本原因（源码里 tableSizeFor 会把传入容量向上取到 2 的幂）");
        System.out.println("也正因为如此，1、17、33 的 hash 低位相同，在 16 个桶时全部落在 1 号桶 -> 碰撞");

        // 顺带演示：new HashMap<>(17) 的实际容量是 32
        System.out.println("new HashMap<>(17) 的实际容量会被向上取整为 32（17 -> 32）");
    }

    /** 第三步：桶内是链表。JDK 7 是头插（扩容时可能成环），JDK 8+ 改成尾插。 */
    private static void collision() {
        System.out.println("\n---- 3. 碰撞与链表 ----");

        SimpleHashMap map = new SimpleHashMap(true);
        // 这些 key 在 16 桶时都落在 1 号桶，用来观察链表长度
        for (int key : new int[]{1, 17, 33}) {
            map.put(key, "v" + key);
        }
        map.printBuckets("1、17、33 全部落在 1 号桶，形成长度为 3 的链表");

        System.out.println("桶内查找：先比 hash，再用 equals 逐个比对，所以链表越长越慢（O(链长)）");
        System.out.println("这也是要求 key 的 equals 写得快、hashCode 分布均匀的原因");

        // equals 重写不规范时，链表里会同时存在两个「看起来一样」的 key
        SimpleHashMap bad = new SimpleHashMap(false);
        bad.put("Aa", 1);
        bad.put("BB", 2);
        System.out.println("\"Aa\" 与 \"BB\" hash 相同但 equals 不同，所以都能存进去，链表长度 = "
                + bad.bucketChainLength("Aa") + "（它们在同一个桶里共存）");
    }

    /** 第四步：扩容。阈值 = 容量 * 0.75，size 超过阈值就翻倍，并把每个节点重新分配到新桶。 */
    private static void resize() {
        System.out.println("\n---- 4. 扩容全过程（阈值 = 容量 x 0.75）----");

        SimpleHashMap map = new SimpleHashMap(true);
        System.out.println("初始 capacity = " + map.capacity() + "，threshold = " + map.threshold());
        for (int key = 1; key <= 20; key++) {
            map.put(key, "v" + key);
            if (key == 12 || key == 13 || key == 20) {
                System.out.println("  put(" + key + ") 后：size = " + map.size()
                        + "，capacity = " + map.capacity() + "，threshold = " + map.threshold());
            }
        }
        map.printBuckets("扩容到 32 之后的桶分布（部分 key 被搬到 index+16 的位置）");

        System.out.println("扩容为什么是「翻倍」：因为 n 变成 2n，(n-1) 的掩码只多了一位高位，");
        System.out.println("每个节点要么留在原下标 i，要么搬到 i + oldCapacity，");
        System.out.println("所以 JDK 8 用 (hash & oldCap) == 0 就判断出该留该走，不需要重算 hash");
        System.out.println("扩容代价：要遍历所有节点并重新分配，所以能预估大小时请用 new HashMap<>(预计元素数/0.75)");
        System.out.println("本例发生了 " + map.resizeTimes() + " 次扩容，阈值依次是 12、24、48……");
    }

    /** 链表转红黑树的条件：链表长度 >= 8 且 容量 >= 64；容量不够时优先扩容而不是树化。 */
    private static void treeifyRule() {
        System.out.println("\n---- 5. 树化规则 ----");

        System.out.println("+---------------------+----------------------------------------------+");
        System.out.println("| 条件                | 动作                                         |");
        System.out.println("+---------------------+----------------------------------------------+");
        System.out.println("| 链长 >= 8 且 容量<64| 先扩容（扩容后链可能被拆短，比树化更划算）   |");
        System.out.println("| 链长 >= 8 且 容量>=64| 该桶的链表转红黑树，查找从 O(n) 变 O(log n) |");
        System.out.println("| 树节点 <= 6         | 退化成链表（避免频繁来回转换）               |");
        System.out.println("| 容量 < 64           | 阈值仍是 cap*0.75，最大 48 个元素           |");
        System.out.println("+---------------------+----------------------------------------------+");
        System.out.println("工程结论：正常情况下碰撞很少，链长 8 的概率极低（泊松分布约 0.00000006），");
        System.out.println("所以红黑树是「防御性设计」，真正该做的是把 hashCode 写均匀、初始化时给够容量");
    }

    /** 全流程小结：把一次 put 拆成 7 步，面试被问「put 的流程」时按这个说。 */
    private static void summary() {
        System.out.println("\n---- 6. 一次 put 的完整流程 ----");

        String[] steps = {
            "1. 计算 hash = (key == null) ? 0 : (h = key.hashCode()) ^ (h >>> 16)",
            "2. 如果 table 为空或长度为 0，先初始化为 16（或指定容量向上取 2 的幂）",
            "3. index = (n - 1) & hash，定位到具体桶",
            "4. 桶为空 -> 直接放新节点",
            "5. 桶不空 -> 比 hash，再用 equals 比 key：相同就覆盖 value 并返回旧值",
            "6. 都不同 -> 追加到链表尾部（JDK 8+）；链长到 8 且容量 >= 64 就树化",
            "7. ++size > threshold（cap * 0.75）-> 扩容为原来的 2 倍并重新分配节点",
        };
        for (String step : steps) {
            System.out.println("  " + step);
        }
        System.out.println("补充：HashMap 线程不安全。并发 put 可能丢数据、size 不准、");
        System.out.println("多线程遍历时也可能抛 ConcurrentModificationException；并发场景用 ConcurrentHashMap");
    }

    // ================= 自定义简化版 HashMap：结构与 JDK 一致，但把中间量全部打印出来 =================

    /**
     * 简化版实现，只保留「数组 + 链表 + 扩容」三件事，没有红黑树、没有树化、没有 null 特殊处理之外的优化。
     * 目的是让每一步都可观测，而不是替代 JDK 的 HashMap。
     */
    static final class SimpleHashMap {

        private static final int DEFAULT_CAPACITY = 16;
        private static final float LOAD_FACTOR = 0.75f;

        /** 每个槽位放的是链表头节点；用 Object[] 是为了避开「不能创建泛型数组」的限制。 */
        private Object[] table;
        private int capacity;
        private int threshold;
        private int size;
        private int resizeTimes;
        private final boolean verbose;

        SimpleHashMap(boolean verbose) {
            this.capacity = DEFAULT_CAPACITY;
            this.table = new Object[capacity];
            this.threshold = (int) (capacity * LOAD_FACTOR);
            this.verbose = verbose;
        }

        int size() {
            return size;
        }

        int capacity() {
            return capacity;
        }

        int threshold() {
            return threshold;
        }

        int resizeTimes() {
            return resizeTimes;
        }

        /** JDK 的扰动函数：让高位也参与定位，减少碰撞。 */
        static int spread(Object key) {
            int h = (key == null) ? 0 : key.hashCode();
            return h ^ (h >>> 16);
        }

        void put(Object key, Object value) {
            int hash = spread(key);
            int index = (capacity - 1) & hash;
            Node head = (Node) table[index];

            // 桶为空：直接放
            if (head == null) {
                table[index] = new Node(hash, key, value, null);
                afterInsert(key, index, 1);
                return;
            }

            // 桶不空：沿链表比对 hash 与 equals
            Node current = head;
            int chainLength = 1;
            while (true) {
                if (current.hash == hash && (current.key == key || (key != null && key.equals(current.key)))) {
                    current.value = value;   // key 相同 -> 覆盖 value，size 不变
                    if (verbose) {
                        System.out.println("  put(" + key + ") 命中已有 key，覆盖 value");
                    }
                    return;
                }
                if (current.next == null) {
                    break;
                }
                current = current.next;
                chainLength++;
            }
            // 追加到链表尾部（JDK 8 的做法；JDK 7 是头插，扩容时可能形成环）
            current.next = new Node(hash, key, value, null);
            afterInsert(key, index, chainLength + 1);
        }

        private void afterInsert(Object key, int index, int chainLength) {
            size++;
            if (verbose) {
                System.out.println("  put(" + key + ") -> 桶 " + index + "，该桶链长 " + chainLength
                        + "，size = " + size);
            }
            if (size > threshold) {
                resize();
            }
        }

        private void resize() {
            int oldCapacity = capacity;
            capacity = oldCapacity << 1;              // 翻倍，保证仍是 2 的幂
            threshold = (int) (capacity * LOAD_FACTOR);
            resizeTimes++;

            Object[] newTable = new Object[capacity];
            int moved = 0;
            for (int i = 0; i < oldCapacity; i++) {
                Node node = (Node) table[i];
                while (node != null) {
                    Node next = node.next;
                    // 掩码多了一位：要么留在 i，要么搬到 i + oldCapacity
                    int newIndex = (capacity - 1) & node.hash;
                    node.next = (Node) newTable[newIndex];
                    newTable[newIndex] = node;
                    if (newIndex != i) {
                        moved++;
                    }
                    node = next;
                }
            }
            // 直接换成新数组：老数组被丢弃，等待 GC
            table = newTable;
            if (verbose) {
                System.out.println("  [扩容] capacity " + oldCapacity + " -> " + capacity
                        + "，threshold -> " + threshold + "，搬迁 "
                        + size + " 个节点（其中 " + moved + " 个换了桶）");
            }
        }

        /** 打表：只打印非空桶，格式为「下标 -> [key1, key2, ...]」。 */
        void printBuckets(String title) {
            System.out.println("  " + title);
            for (int i = 0; i < capacity; i++) {
                Node node = (Node) table[i];
                if (node == null) {
                    continue;
                }
                List<Object> keys = new ArrayList<>();
                while (node != null) {
                    keys.add(node.key);
                    node = node.next;
                }
                System.out.printf("    桶 %-2d -> %s%s%n", i, keys,
                        keys.size() > 1 ? "（碰撞，链长 " + keys.size() + "）" : "");
            }
        }

        int bucketChainLength(Object key) {
            int index = (capacity - 1) & spread(key);
            Node node = (Node) table[index];
            int length = 0;
            while (node != null) {
                length++;
                node = node.next;
            }
            return length;
        }

        /** 链表节点：JDK 里叫 Node（JDK 7 叫 Entry），字段就是 hash、key、value、next。 */
        static final class Node {
            final int hash;
            final Object key;
            Object value;
            Node next;

            Node(int hash, Object key, Object value, Node next) {
                this.hash = hash;
                this.key = key;
                this.value = value;
                this.next = next;
            }
        }
    }
}
