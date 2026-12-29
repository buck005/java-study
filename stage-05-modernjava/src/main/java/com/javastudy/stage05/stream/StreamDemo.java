package com.javastudy.stage05.stream;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;

/**
 * 【本节目标】
 * 1. 会创建流：集合、数组、Stream.of、IntStream.range。
 * 2. 分清中间操作（惰性，返回 Stream）与终端操作（触发执行，返回结果）。
 * 3. 掌握 filter / map / flatMap / distinct / sorted / limit / skip / peek 与
 *    forEach / count / collect / reduce / anyMatch / findFirst。
 * 4. 掌握 Collectors 常用收集器：toList / toMap / groupingBy / partitioningBy / joining / counting / summingInt。
 * 5. 亲眼看到「惰性求值」「流不可复用」「装箱开销」「并行流的坑」四件事。
 *
 * 【阅读顺序】
 * createStreams -> intermediateOps -> terminalOps -> collectors -> lazyEvaluation -> streamReuse -> primitiveStreams -> parallelStream
 *
 * 【观察点】
 * - 不写终端操作，控制台一行都不会打印：流只是「配方」，不是「已经算好的结果」。
 * - 同一个 Stream 对象第二次用就会抛 IllegalStateException。
 * - 并行流不是银弹：小数据更慢，有状态/有副作用就出错。
 */
public class StreamDemo {

    /** 供分组统计用的临时载体，record 是写这种「一次性数据结构」最省事的方式 */
    record Employee(String name, String dept, int salary) {
    }

    private static final List<Employee> EMPLOYEES = List.of(
            new Employee("张三", "研发", 30000),
            new Employee("李四", "研发", 26000),
            new Employee("王五", "产品", 22000),
            new Employee("赵六", "产品", 24000),
            new Employee("钱七", "运营", 15000),
            new Employee("孙八", "运营", 18000)
    );

    public static void run() {
        System.out.println("[1] 创建流的四种方式");
        createStreams();
        System.out.println("[2] 中间操作");
        intermediateOps();
        System.out.println("[3] 终端操作");
        terminalOps();
        System.out.println("[4] Collectors 收集器");
        collectors();
        System.out.println("[5] 惰性求值证明");
        lazyEvaluation();
        System.out.println("[6] 流不可复用");
        streamReuse();
        System.out.println("[7] 基本类型流与装箱开销");
        primitiveStreams();
        System.out.println("[8] 并行流 parallelStream");
        parallelStream();
    }

    private static void createStreams() {
        // 1) 集合（最常用）
        List<String> list = List.of("a", "b", "c");
        System.out.println("  集合.stream()：" + list.stream().count() + " 个元素");

        // 2) 数组：Arrays.stream 支持 int[]/long[]/double[] 生成基本类型流
        int[] numbers = {3, 1, 4, 1, 5};
        System.out.println("  Arrays.stream(int[]).sum() = " + Arrays.stream(numbers).sum());

        // 3) Stream.of：直接给若干值
        System.out.println("  Stream.of(...)： " + Stream.of("x", "y", "z").collect(Collectors.joining("-")));

        // 4) IntStream.range / rangeClosed：数值区间，左闭右开 vs 左闭右闭
        System.out.println("  IntStream.range(1, 5) 上限不含：" + IntStream.range(1, 5).boxed().toList());
        System.out.println("  IntStream.rangeClosed(1, 5) 上限含：" + IntStream.rangeClosed(1, 5).boxed().toList());

        // 另外两种常见来源：Stream.iterate（无限流必须配 limit）、Stream.empty
        System.out.println("  Stream.iterate + limit：" + Stream.iterate(1, n -> n * 2).limit(5).toList());
        System.out.println("  Stream.empty().count() = " + Stream.empty().count());

        // 与 JS 对照：Array.from({length:5},(_,i)=>i) 得到的是真数组，立即求值；
        // Java 的 Stream 是惰性的、一次性的、可以并行的数据处理管道，三者定位并不相同。
    }

    private static void intermediateOps() {
        List<String> words = List.of("java", "stream", "lambda", "java", "record", "stream", "io");

        // filter：保留满足条件的元素（对照 JS 的 Array.prototype.filter）
        System.out.println("  filter 长度>4：" + words.stream().filter(w -> w.length() > 4).toList());

        // map：一对一转换（对照 JS 的 map）
        System.out.println("  map 转大写：" + words.stream().map(String::toUpperCase).toList());

        // distinct：去重，依赖元素的 equals/hashCode
        System.out.println("  distinct：" + words.stream().distinct().toList());

        // sorted：无参要求元素实现 Comparable；带 Comparator 更常用
        List<Employee> sortedBySalary = EMPLOYEES.stream()
                .sorted(Comparator.comparingInt(Employee::salary).reversed())
                .toList();
        System.out.println("  sorted 薪资倒序：" + sortedBySalary.stream().map(Employee::name).toList());

        // limit / skip：截取，注意 skip 在数据量大时仍需扫描前面被丢弃的元素
        System.out.println("  skip(1).limit(3)：" + words.stream().skip(1).limit(3).toList());

        // flatMap：一对多再拍平。对照 JS 的 arr.flatMap，但 Java 需要返回一个 Stream
        List<List<Integer>> nested = List.of(List.of(1, 2), List.of(3), List.of(4, 5));
        System.out.println("  flatMap 拍平：" + nested.stream().flatMap(List::stream).toList());

        // peek：调试用，看一眼流经此处的元素；不要用它写业务副作用
        List<String> peeked = words.stream()
                .filter(w -> w.length() > 4)
                .peek(w -> System.out.println("    peek 经过：" + w))
                .distinct()
                .sorted()
                .skip(1)
                .limit(2)
                .toList();
        System.out.println("  组合结果：" + peeked);

        // 中间操作的关键性质：返回的仍然是 Stream，所以可以继续链式；此时并没有真正执行。
    }

    private static void terminalOps() {
        List<Integer> numbers = List.of(1, 2, 3, 4, 5, 6);

        // forEach：遍历消费（有副作用，顺序在并行流下不保证）
        System.out.print("  forEach：");
        numbers.stream().filter(n -> n % 2 == 0).forEach(n -> System.out.print(n + " "));
        System.out.println();

        System.out.println("  count：" + numbers.stream().count());

        // collect：收集成集合，最常用的终端操作
        Set<Integer> evens = numbers.stream().filter(n -> n % 2 == 0).collect(Collectors.toSet());
        System.out.println("  collect(toSet)：" + evens);

        // reduce：归约成一个值。第一个参数是初始值（无初始值版本返回 Optional）
        int sum = numbers.stream().reduce(0, Integer::sum);
        Optional<Integer> product = numbers.stream().reduce((a, b) -> a * b);
        System.out.println("  reduce 求和：" + sum + "，reduce 求积：" + product.orElse(0));

        // anyMatch / allMatch / noneMatch：短路判断，命中即停止（对照 JS 的 some/every）
        System.out.println("  anyMatch 有大于 5 的数：" + numbers.stream().anyMatch(n -> n > 5));
        System.out.println("  allMatch 都大于 0：" + numbers.stream().allMatch(n -> n > 0));

        // findFirst / findAny：返回 Optional，空流时是 Optional.empty()
        Optional<Integer> firstBig = numbers.stream().filter(n -> n > 3).findFirst();
        System.out.println("  findFirst 第一个大于 3 的数：" + firstBig.orElse(-1));
        System.out.println("  findFirst 找不到时：" + numbers.stream().filter(n -> n > 100).findFirst());

        // 终端操作之后流就消费掉了，不能再使用（见 streamReuse）。
    }

    private static void collectors() {
        // toList（JDK 16+ 的 Stream.toList() 返回不可变 List；Collectors.toList() 可变但未指定实现类）
        System.out.println("  toList：" + EMPLOYEES.stream().map(Employee::name).collect(Collectors.toList()));

        // toMap：key 冲突会抛 IllegalStateException，所以生产代码一定想清楚要不要合并函数
        Map<String, Integer> salaryMap = EMPLOYEES.stream()
                .collect(Collectors.toMap(Employee::name, Employee::salary, (a, b) -> a, TreeMap::new));
        System.out.println("  toMap：" + salaryMap);

        // groupingBy：分组，对照 JS 里手写的 reduce + 对象累加
        Map<String, List<Employee>> byDept = EMPLOYEES.stream().collect(Collectors.groupingBy(Employee::dept));
        System.out.println("  groupingBy 部门：" + byDept);

        // groupingBy + counting：每组数量
        System.out.println("  groupingBy + counting：" + EMPLOYEES.stream()
                .collect(Collectors.groupingBy(Employee::dept, Collectors.counting())));

        // groupingBy + summingInt：每组求和（薪资单位是元，用整型；金额在生产代码里应该用 BigDecimal）
        System.out.println("  groupingBy + summingInt：" + EMPLOYEES.stream()
                .collect(Collectors.groupingBy(Employee::dept, TreeMap::new, Collectors.summingInt(Employee::salary))));

        // partitioningBy：按布尔条件分成两组，key 一定是 true/false（比 groupingBy 更明确语义）
        Map<Boolean, List<Employee>> partition = EMPLOYEES.stream()
                .collect(Collectors.partitioningBy(e -> e.salary() >= 22000));
        System.out.println("  partitioningBy 月薪>=22000 的人数：" + partition.get(true).size()
                + "，低于的人数：" + partition.get(false).size());

        // joining：拼接成字符串，可以带分隔符/前缀/后缀
        System.out.println("  joining：" + EMPLOYEES.stream().map(Employee::name).collect(Collectors.joining("、", "[", "]")));
    }

    private static void lazyEvaluation() {
        List<String> words = List.of("alpha", "beta", "gamma", "delta");

        System.out.println("  构建流 + 中间操作（注意下面没有任何 filter/map 的输出）");
        Stream<String> lazy = words.stream()
                .filter(w -> {
                    System.out.println("    filter 执行了，元素=" + w);
                    return w.length() > 4;
                })
                .map(w -> {
                    System.out.println("    map 执行了，元素=" + w);
                    return w.toUpperCase();
                });
        System.out.println("  流已经构建完成，但中间操作一次都没执行，因为还没有终端操作");

        System.out.println("  现在调用终端操作 forEach：");
        lazy.forEach(w -> System.out.println("    forEach 拿到：" + w));

        // 惰性求值带来的两个后果：
        // 1) 性能：数据可能只被遍历一次，甚至可以短路（findFirst/anyMatch 命中后不再处理后续元素）。
        // 2) 坑：在中间操作里写日志/计数器，不调用终端操作就什么都不会发生，很容易误判「代码没生效」。
    }

    private static void streamReuse() {
        Stream<String> once = Stream.of("a", "b", "c");
        System.out.println("  第一次使用 count() = " + once.count());
        try {
            once.count();
        } catch (IllegalStateException e) {
            System.out.println("  第二次使用抛异常：" + e.getClass().getSimpleName()
                    + "（stream has already been operated upon or closed）");
        }
        // 为什么不允许复用：Stream 的实现可能来自 IO、可能并行切分、可能已经关闭，
        // 复用语义无法统一，所以干脆禁止。需要反复遍历就重新 list.stream() 或先收集成集合。
    }

    private static void primitiveStreams() {
        // IntStream/LongStream/DoubleStream 是基本类型特化流，元素不装箱，还有 sum/average/max 等专用方法
        System.out.println("  IntStream.sum = " + IntStream.rangeClosed(1, 100).sum());
        System.out.println("  IntStream.average = " + IntStream.rangeClosed(1, 100).average().orElse(0));

        List<Integer> boxed = IntStream.rangeClosed(1, 1_000_000).boxed().collect(Collectors.toList());

        long start = System.nanoTime();
        long boxedSum = boxed.stream().mapToLong(Integer::longValue).sum();
        long boxedCost = System.nanoTime() - start;

        start = System.nanoTime();
        long primitiveSum = LongStream.rangeClosed(1, 1_000_000).sum();
        long primitiveCost = System.nanoTime() - start;

        System.out.println("  Stream<Integer> 求和 = " + boxedSum + "，耗时 " + boxedCost / 1000 + " 微秒");
        System.out.println("  LongStream 求和 = " + primitiveSum + "，耗时 " + primitiveCost / 1000 + " 微秒");
        System.out.println("  为什么：Stream<Integer> 的每个元素都是堆上的 Integer 对象，还有拆箱开销与 GC 压力；");
        System.out.println("  数据量大或性能敏感时优先用 IntStream/LongStream，或用 mapToInt 尽早转成基本类型流。");
    }

    private static void parallelStream() {
        long start = System.nanoTime();
        long sequential = LongStream.rangeClosed(1, 20_000_000).sum();
        long sequentialCost = System.nanoTime() - start;

        start = System.nanoTime();
        long parallel = LongStream.rangeClosed(1, 20_000_000).parallel().sum();
        long parallelCost = System.nanoTime() - start;

        System.out.println("  串行结果 = " + sequential + "，耗时 " + sequentialCost / 1_000_000 + " 毫秒");
        System.out.println("  并行结果 = " + parallel + "，耗时 " + parallelCost / 1_000_000 + " 毫秒，两者一致：" + (sequential == parallel));
        System.out.println("  注意：这个例子没有副作用也没有顺序要求，sum 是内置的归约，才能保证结果正确。");

        System.out.print("  并行流 forEach 不保证顺序：");
        IntStream.rangeClosed(1, 8).parallel().forEach(i -> System.out.print(i + " "));
        System.out.println();
        System.out.print("  需要顺序时用 forEachOrdered：");
        IntStream.rangeClosed(1, 8).parallel().forEachOrdered(i -> System.out.print(i + " "));
        System.out.println();

        System.out.println("  并行流的适用与陷阱：");
        System.out.println("    1) 适合：数据量大、每个元素计算重、无状态且无副作用、底层是可高效切分的结构（数组/ArrayList/IntStream）");
        System.out.println("    2) 不适合：数据量小（线程调度开销反而更慢）、LinkedList（切分成本高）、有顺序要求、需要共享可变状态");
        System.out.println("    3) 致命错误：parallelStream 里往普通 ArrayList 里 add，会漏数据甚至抛 ArrayIndexOutOfBoundsException");
        System.out.println("    4) 它用的是公共 ForkJoinPool，IO 阻塞会拖垮整个 JVM 的并行任务，IO 密集请换线程池/虚拟线程");

        // 演示正确做法：让收集器自己去合并，而不是手动 add 到共享集合
        List<Integer> collected = IntStream.rangeClosed(1, 20).parallel().filter(i -> i % 3 == 0).boxed().collect(Collectors.toList());
        List<Integer> sortedCollected = new ArrayList<>(collected);
        sortedCollected.sort(Comparator.naturalOrder());
        System.out.println("  并行 filter 后收集（收集器负责合并，结果正确）：" + sortedCollected);
    }
}
