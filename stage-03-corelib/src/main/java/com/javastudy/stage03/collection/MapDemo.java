package com.javastudy.stage03.collection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 【本节目标】
 * 1. 把 Map 当成「对象 / JSON」来用：key 唯一、value 任意，比 JS 的 Object 更严格也更可控。
 * 2. 掌握 put / get / remove，以及三个高频方法：getOrDefault、computeIfAbsent、merge。
 * 3. 会正确遍历 Map（entrySet 是唯一推荐的遍历方式）。
 * 4. 分清 HashMap（无序）、LinkedHashMap（插入序）、TreeMap（按 key 排序），并会「按值排序」。
 *
 * 【阅读顺序】
 * 1. {@link #basicOps()}          增删改查
 * 2. {@link #threeUsefulMethods()}  getOrDefault / computeIfAbsent / merge
 * 3. {@link #iterateMap()}        遍历的四种写法
 * 4. {@link #orderedMaps()}       LinkedHashMap 与 TreeMap
 * 5. {@link #sortByValue()}       按值排序（业务里最常见）
 *
 * 【观察点】
 * - key 的类型可以不是 String，这在 JS 里做不到（JS 的对象键会被转成字符串）。
 * - HashMap 的打印顺序不是插入顺序，别写依赖顺序的代码。
 * - get 一个不存在的 key 返回 null，不会像 JS 那样返回 undefined，也不会报错。
 */
public class MapDemo {

    public static void run() {
        basicOps();
        threeUsefulMethods();
        iterateMap();
        orderedMaps();
        sortByValue();
    }

    /** 基础增删改查。注意 put 的返回值是「被覆盖的旧值」，可以用来判断是新增还是更新。 */
    private static void basicOps() {
        System.out.println("---- 1. HashMap 基础用法 ----");

        Map<String, Integer> stock = new HashMap<>();
        System.out.println("put(\"apple\", 10) 返回旧值 = " + stock.put("apple", 10) + "  -> 之前没有，返回 null");
        System.out.println("put(\"apple\", 12) 返回旧值 = " + stock.put("apple", 12) + "  -> 覆盖并返回 10");
        stock.put("banana", 5);
        stock.put("cherry", 0);
        System.out.println("当前 map = " + stock + "，size = " + stock.size());

        System.out.println("get(\"apple\") = " + stock.get("apple"));
        System.out.println("get(\"durian\") = " + stock.get("durian") + "  -> 不存在返回 null，不会抛异常");
        System.out.println("containsKey(\"banana\") = " + stock.containsKey("banana"));
        System.out.println("containsValue(0) = " + stock.containsValue(0) + "  -> 按值查找要遍历，O(n)");

        System.out.println("remove(\"cherry\") 返回被删的值 = " + stock.remove("cherry"));
        System.out.println("putIfAbsent(\"banana\", 99) 返回 = " + stock.putIfAbsent("banana", 99)
                + "，banana 仍是 " + stock.get("banana"));

        // keySet / values / entrySet 是三个视图，改动 Map 会反映到视图上
        System.out.println("keySet = " + stock.keySet() + "，values = " + stock.values());

        // 坑：key 为 null。HashMap 允许一个 null key（放在 0 号桶），Hashtable 不允许
        stock.put(null, 1);
        System.out.println("HashMap 允许 null key = " + stock.get(null) + "，此时 map = " + stock);

        System.out.println("对照 JS：obj[key] 不存在得到 undefined；Java 的 get 返回 null，";
        System.out.println("如果 value 是 Integer 而你又直接拿去运算，null 拆箱会 NPE —— 这就是 getOrDefault 存在的理由");
    }

    /**
     * 三个「写得少又不出错」的方法，是做分组、计数的核心工具：
     * getOrDefault：读不到给默认值；computeIfAbsent：没有就现算一个塞进去；
     * merge：存在就按规则合并，不存在就直接放。
     */
    private static void threeUsefulMethods() {
        System.out.println("\n---- 2. getOrDefault / computeIfAbsent / merge ----");

        Map<String, Integer> counter = new HashMap<>();
        counter.put("apple", 3);

        // 1) getOrDefault：最直白的计数写法，不会 NPE
        int appleCount = counter.getOrDefault("apple", 0);
        int durianCount = counter.getOrDefault("durian", 0);
        System.out.println("getOrDefault 读取：apple = " + appleCount + "，durian = " + durianCount);

        // 2) merge：存在则 value + 新值，不存在则直接放入。统计词频的标准写法
        List<String> words = List.of("java", "go", "java", "kotlin", "java", "go");
        Map<String, Integer> wordCount = new HashMap<>();
        for (String word : words) {
            wordCount.merge(word, 1, Integer::sum);
        }
        System.out.println("merge 统计词频 = " + wordCount);

        // 3) computeIfAbsent：key 不存在时才执行函数并把结果放进去（适合「分组」）
        Map<String, List<String>> groupByLength = new HashMap<>();
        for (String word : words) {
            // 如果直接 groupByLength.get(len).add(word)，第一次就 NPE 了
            groupByLength.computeIfAbsent(String.valueOf(word.length()), k -> new ArrayList<>()).add(word);
        }
        System.out.println("computeIfAbsent 分组 = " + groupByLength);

        // computeIfPresent / compute：存在才改 / 总是按函数计算
        Map<String, Integer> price = new HashMap<>(Map.of("book", 50, "pen", 5));
        price.computeIfPresent("book", (k, v) -> v - 10);
        price.compute("pen", (k, v) -> v == null ? 1 : v * 2);
        System.out.println("computeIfPresent/compute 之后 = " + price);

        System.out.println("对照 JS：obj[k] = (obj[k] || 0) + 1 是 JS 的常见写法，");
        System.out.println("Java 里因为 null 不能参与运算，要么 getOrDefault 给默认值，要么就用 merge");
    }

    /** 遍历：entrySet 是唯一推荐的写法（一次拿到 key 和 value，不重复查哈希）。 */
    private static void iterateMap() {
        System.out.println("\n---- 3. 遍历 Map ----");

        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("one", 1);
        map.put("two", 2);
        map.put("three", 3);

        // 方式一：entrySet（推荐）
        StringBuilder byEntry = new StringBuilder();
        for (Map.Entry<String, Integer> entry : map.entrySet()) {
            byEntry.append(entry.getKey()).append('=').append(entry.getValue()).append(' ');
        }
        System.out.println("entrySet 遍历  -> " + byEntry.toString().trim());

        // 方式二：keySet + get，会多一次查表，能不用就不用
        StringBuilder byKey = new StringBuilder();
        for (String key : map.keySet()) {
            byKey.append(key).append('=').append(map.get(key)).append(' ');
        }
        System.out.println("keySet + get   -> " + byKey.toString().trim());

        // 方式三：forEach（Lambda），只读时最简短
        StringBuilder byLambda = new StringBuilder();
        map.forEach((k, v) -> byLambda.append(k).append('=').append(v).append(' '));
        System.out.println("forEach        -> " + byLambda.toString().trim());

        // 方式四：迭代器，需要在遍历中 remove 时使用
        StringBuilder byIterator = new StringBuilder();
        var it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Integer> entry = it.next();
            byIterator.append(entry.getKey()).append('=').append(entry.getValue()).append(' ');
        }
        System.out.println("迭代器遍历     -> " + byIterator.toString().trim());

        System.out.println("注意：遍历 entrySet 时直接 entry.setValue(x) 可以修改值，但增删 key 仍要抛异常（见 IteratorDemo）");
    }

    /** LinkedHashMap 记录插入顺序（也可按访问顺序排序做 LRU），TreeMap 按 key 排序。 */
    private static void orderedMaps() {
        System.out.println("\n---- 4. LinkedHashMap 与 TreeMap ----");

        Map<String, Integer> hashMap = new HashMap<>();
        hashMap.put("banana", 2);
        hashMap.put("apple", 1);
        hashMap.put("cherry", 3);
        System.out.println("HashMap       = " + hashMap + "  -> 顺序由哈希决定");

        Map<String, Integer> linkedHashMap = new LinkedHashMap<>();
        linkedHashMap.put("banana", 2);
        linkedHashMap.put("apple", 1);
        linkedHashMap.put("cherry", 3);
        System.out.println("LinkedHashMap = " + linkedHashMap + "  -> 保持插入顺序");

        Map<String, Integer> treeMap = new TreeMap<>();
        treeMap.put("banana", 2);
        treeMap.put("apple", 1);
        treeMap.put("cherry", 3);
        System.out.println("TreeMap       = " + treeMap + "  -> 按 key 自然序排好");

        // TreeMap 的排序相关方法：取最小/最大 key、取子区间
        TreeMap<Integer, String> ranking = new TreeMap<>(Map.of(3, "Kotlin", 1, "Java", 2, "Go"));
        System.out.println("TreeMap 排序 = " + ranking);
        System.out.println("firstKey = " + ranking.firstKey() + "，lastKey = " + ranking.lastKey());
        System.out.println("headMap(2) 小于 2 的 = " + ranking.headMap(2) + "（左开右闭语义要小心，这里不含 2）");
        System.out.println("floorEntry(2) = " + ranking.floorEntry(2));

        // 自定义排序：按 key 长度
        Comparator<String> keyLengthOrder = Comparator.comparingInt(String::length);
        Map<String, Integer> byKeyLength = new TreeMap<>(keyLengthOrder);
        byKeyLength.putAll(Map.of("bbb", 3, "a", 1, "cc", 2));
        System.out.println("按 key 长度排序的 TreeMap = " + byKeyLength);

        System.out.println("选择：默认 HashMap；需要前端展示时保持顺序用 LinkedHashMap；");
        System.out.println("需要排序/区间查询用 TreeMap（O(log n)，比 HashMap 的 O(1) 慢）");
    }

    /** 按值排序：Map 本身不提供，需要把 entrySet 转成 List 再排序，最后装回 LinkedHashMap 保住顺序。 */
    private static void sortByValue() {
        System.out.println("\n---- 5. 按值排序 ----");

        Map<String, Integer> scores = new HashMap<>();
        scores.put("张三", 88);
        scores.put("李四", 95);
        scores.put("王五", 95);
        scores.put("赵六", 60);
        System.out.println("原始 map = " + scores);

        // 转成 List<Map.Entry> 才能排序：Map 的 entrySet 是 Set，没有顺序但能转 List
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(scores.entrySet());
        // 值降序；值相同再按 key 升序，保证结果稳定可复现
        entries.sort(Map.Entry.<String, Integer>comparingByValue(Comparator.<Integer>reverseOrder())
                .thenComparing(Map.Entry.<String, Integer>comparingByKey()));

        Map<String, Integer> sorted = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : entries) {
            sorted.put(entry.getKey(), entry.getValue());
        }
        System.out.println("按分数降序 = " + sorted);

        // 取 Top 2：排序后截断即可
        System.out.println("Top 2 = " + entries.subList(0, 2));

        System.out.println("关键点：HashMap 本身无序，排序结果必须装进 LinkedHashMap，否则顺序又丢了");
        System.out.println("JS 里是 Object.entries(obj).sort((a,b) => b[1]-a[1])，思路完全一致");
    }
}
