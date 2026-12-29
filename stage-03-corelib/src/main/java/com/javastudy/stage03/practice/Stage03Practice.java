package com.javastudy.stage03.practice;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 【本节目标】
 * 用 6 个小任务把阶段 3 的知识点串起来：Map/List/Set、BigDecimal、异常、IO。
 *
 * 【阅读顺序】
 * 1. 先只看上半部分「练习区」，自己动手把 6 个 TODO 补完（不要偷看下面）。
 * 2. 写完运行 {@link com.javastudy.stage03.Main}，对照「参考答案」区的输出。
 * 3. 如果结果不一致，先看断言里打印的期望值，再回头看自己哪一步的集合类型选错了。
 *
 * 【观察点】
 * - 每个任务都刻意选了「必须用对集合类型」的场景：保序用 LinkedHashSet、分组用 computeIfAbsent。
 * - 第 4 题的余数处理和第 6 题的自定义异常，是工作里最容易写错的两处。
 * - 参考答案都写在文件末尾的「===== 参考答案 =====」区域，方法名以 answer 开头。
 */
public class Stage03Practice {

    // ==================================================================================
    // 练习区：把下面 6 个方法补完（当前返回空值，Main 不会调用它们）
    // ==================================================================================

    /**
     * 任务 1：统计一段文本中每个单词出现的次数，并按「次数降序、次数相同按单词升序」排序。
     * 提示：先 split，再用 Map.merge 计数，最后把 entrySet 转成 List 排序后装进 LinkedHashMap。
     */
    public static Map<String, Integer> task1CountWords(String text) {
        // TODO: 实现词频统计与排序
        return new HashMap<>();
    }

    /**
     * 任务 2：List 去重并保持首次出现的顺序。
     * 提示：想想哪个 Set 能保序，以及去重后要不要转回 List。
     */
    public static <T> List<T> task2DistinctInOrder(List<T> source) {
        // TODO: 去重且保序
        return new ArrayList<>();
    }

    /**
     * 任务 3：把 Map<String, List<Integer>> 转成 Map<String, Integer>，value 是列表里所有数字之和。
     * 注意：空列表要得到 0，而不是 null；也不要因为 null 元素而 NPE。
     */
    public static Map<String, Integer> task3SumValues(Map<String, List<Integer>> source) {
        // TODO: 把每个 key 对应的列表求和
        return new HashMap<>();
    }

    /**
     * 任务 4：把金额均摊给若干人，保留 2 位小数，且「所有人拿到的钱加起来必须等于原金额」。
     * 提示：前 n-1 个人用 divide(人数, 2, RoundingMode.DOWN)，最后一个人用原金额减去前面已分配的部分。
     */
    public static List<BigDecimal> task4SplitAmount(BigDecimal amount, int people) {
        // TODO: 分摊金额，余数给最后一个人
        return new ArrayList<>();
    }

    /**
     * 任务 5：统计某个目录（含子目录）下所有 .java 文件的总行数。
     * 提示：Files.walk + filter，逐个文件统计行数；注意 Stream 要关闭，且目录不存在时不要抛异常。
     */
    public static long task5CountJavaLines(Path dir) throws IOException {
        // TODO: 统计 .java 总行数
        return 0L;
    }

    /**
     * 任务 6：读取一个文本文件的第一行；文件不存在、读失败等统一包装成自定义异常。
     * 要求：必须用 try-with-resources 关闭流，并且保留原始异常作为 cause。
     */
    public static String task6ReadFirstLine(Path file) throws PracticeException {
        // TODO: 用 try-with-resources 读第一行，失败时抛 PracticeException
        return "";
    }

    /** 任务 6 要用的自定义异常：受检异常，调用方必须处理。 */
    public static class PracticeException extends Exception {
        public PracticeException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    // ==================================================================================
    // ===== 参考答案 =====
    // 先自己写，写完再对照；每个方法都写了「为什么这么写」的关键注释。
    // ==================================================================================

    /** 参考 1：词频统计 + 排序。 */
    public static Map<String, Integer> answer1CountWords(String text) {
        Map<String, Integer> counts = new HashMap<>();
        // split 的参数是正则：非字母字符作为分隔符；转小写避免 Java 与 java 被算成两个词
        for (String word : text.toLowerCase().split("[^a-z]+")) {
            if (word.isEmpty()) {
                continue;   // 分隔符开头/结尾会产生空串，必须跳过，否则会统计出 ""
            }
            counts.merge(word, 1, Integer::sum);
        }

        // Map 本身无序，排序必须借助 List
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(counts.entrySet());
        entries.sort(Map.Entry.<String, Integer>comparingByValue(Comparator.<Integer>reverseOrder())
                .thenComparing(Map.Entry.<String, Integer>comparingByKey()));

        Map<String, Integer> sorted = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : entries) {
            sorted.put(entry.getKey(), entry.getValue());
        }
        return sorted;
    }

    /** 参考 2：LinkedHashSet 去重保序，再转回 List。 */
    public static <T> List<T> answer2DistinctInOrder(List<T> source) {
        Set<T> distinct = new LinkedHashSet<>(source);
        return new ArrayList<>(distinct);   // 转成新的 List，避免调用方拿到不可变集合
    }

    /** 参考 3：遍历 entry，用累加而不是覆盖。 */
    public static Map<String, Integer> answer3SumValues(Map<String, List<Integer>> source) {
        Map<String, Integer> result = new HashMap<>();
        for (Map.Entry<String, List<Integer>> entry : source.entrySet()) {
            int sum = 0;
            for (Integer value : entry.getValue()) {
                if (value != null) {   // 列表里可能有 null，直接加会 NPE
                    sum += value;
                }
            }
            result.put(entry.getKey(), sum);
        }
        return result;
    }

    /** 参考 4：先按 DOWN 截断，再把差额补给最后一个人，保证总额守恒。 */
    public static List<BigDecimal> answer4SplitAmount(BigDecimal amount, int people) {
        if (people <= 0) {
            throw new IllegalArgumentException("人数必须大于 0");
        }
        BigDecimal count = BigDecimal.valueOf(people);
        BigDecimal each = amount.divide(count, 2, RoundingMode.DOWN);
        BigDecimal allocated = each.multiply(BigDecimal.valueOf(people - 1L));
        BigDecimal last = amount.subtract(allocated);

        List<BigDecimal> result = new ArrayList<>();
        for (int i = 0; i < people - 1; i++) {
            result.add(each);
        }
        result.add(last);
        return result;
    }

    /** 参考 5：Files.walk + filter + lines().count()。 */
    public static long answer5CountJavaLines(Path dir) {
        if (dir == null || !Files.isDirectory(dir)) {
            return 0L;   // 目录不存在时返回 0，而不是抛异常
        }
        long total = 0;
        try (Stream<Path> paths = Files.walk(dir)) {
            List<Path> javaFiles = paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".java"))
                    .toList();
            for (Path javaFile : javaFiles) {
                try (Stream<String> lines = Files.lines(javaFile, StandardCharsets.UTF_8)) {
                    total += lines.count();
                } catch (IOException ex) {
                    // 单个文件读失败不影响整体统计，跳过即可（真实项目应记日志）
                    System.out.println("  跳过无法读取的文件：" + javaFile.getFileName());
                }
            }
        } catch (IOException ex) {
            System.out.println("遍历目录失败：" + ex.getMessage());
            return total;
        }
        return total;
    }

    /** 参考 6：try-with-resources + 自定义异常 + 异常链。 */
    public static String answer6ReadFirstLine(Path file) throws PracticeException {
        if (file == null || !Files.exists(file)) {
            throw new PracticeException("文件不存在: " + file, null);
        }
        // try-with-resources 会在结束时自动 close，即使 readLine 抛异常
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line = reader.readLine();
            return line == null ? "" : line;
        } catch (IOException ex) {
            // 包装成自定义异常，并把原始异常作为 cause，避免丢堆栈
            throw new PracticeException("读取文件失败: " + file, ex);
        }
    }
}
