package com.javastudy.stage01.practice;

import java.util.Arrays;

/**
 * 【本节目标】
 * 1. 用 6 道小题把「运算符 / 流程控制 / 数组 / 方法 / 字符串」串起来，检验是否真的会写而不是看懂。
 * 2. 养成「先写 TODO 自己实现，再对照参考答案」的习惯：看懂 ≠ 会写。
 * 3. 参考答案里刻意用了不同的实现角度（StringBuilder、Arrays 工具、递归），请对比自己的写法。
 *
 * 【阅读顺序】
 * 先从上往下看每个 TODO 的注释（有提示），自己实现；全部写完后，再看文件末尾「===== 参考答案 =====」里的 Answers 类。
 *
 * 【观察点】
 * Main 会调用 Answers 里的参考实现并打印结果，你可以用同样的输入调用自己的 TODO 方法，对比输出是否一致。
 * 注意边界输入：2024 / 1900 / 2000 年的闰年判断、空数组、含重复元素的数组、多余空格。
 */
public class Stage01Practice {

    // ==================================================================
    // 任务区：先自己写，不要急着往下翻参考答案
    // ==================================================================

    // TODO 任务1：判断闰年
    //  规则：能被 4 整除且不能被 100 整除，或者能被 400 整除。
    //  提示：用 % 和 && / || 组合成一个 boolean 表达式直接 return；注意 || 的优先级要加括号才不容易看错。
    public static boolean isLeapYear(int year) {
        // TODO 在这里实现
        return false;
    }

    // TODO 任务2：打印九九乘法表
    //  期望形状：第 i 行打印 i 个算式，例如 "1x1=1"、"1x2=2  2x2=4" ...
    //  提示：外层 i 从 1 到 9，内层 j 从 1 到 i；行内拼接用 StringBuilder 比 += 更专业。
    public static void printMultiplicationTable() {
        // TODO 在这里实现
    }

    // TODO 任务3：数组去重并升序排序
    //  例如 [3, 1, 3, 5, 1, 9] -> [1, 3, 5, 9]；空数组返回长度 0 的数组，不要返回 null。
    //  提示：先 Arrays.sort，再用「双指针写回」的思路去重（因为排好序后重复元素一定相邻），
    //  最后用 Arrays.copyOf 截出有效长度。
    public static int[] dedupAndSort(int[] arr) {
        // TODO 在这里实现
        return new int[0];
    }

    // TODO 任务4：反转句子中的单词顺序
    //  例如 "hello world from java" -> "java from hello world"；单词内部字符顺序不变。
    //  提示：先 trim，再用 split("\\s+") 按「一个或多个空白」切分，然后倒序遍历拼接。
    //  注意：Java 的 split 参数是正则表达式，" " 和 "\\s+" 的结果不一样（连续空格会产生空串）。
    public static String reverseWords(String sentence) {
        // TODO 在这里实现
        return "";
    }

    // TODO 任务5：递归求斐波那契数列第 n 项
    //  fib(0) = 0，fib(1) = 1，fib(n) = fib(n-1) + fib(n-2)；返回 long 是因为后面增长很快。
    //  提示：先写终止条件（n <= 1 直接返回 n），再写递归调用；顺手想想 n = 40 时为什么很慢。
    public static long fibonacci(int n) {
        // TODO 在这里实现
        return 0;
    }

    // TODO 任务6：二维数组转置（行列互换）
    //  例如 {{1,2,3},{4,5,6}} -> {{1,4},{2,5},{3,6}}
    //  提示：新数组的维度是 [原列数][原行数]；注意每行长度可能不同（锯齿数组）时要用 matrix[i].length。
    public static int[][] transpose(int[][] matrix) {
        // TODO 在这里实现
        return new int[0][0];
    }

    // ==================================================================
    // ===== 参考答案 =====
    // 建议：至少自己写完一版再对照，重点看边界处理与工具方法的用法差异
    // ==================================================================
    public static final class Answers {

        // 工具类不需要被实例化，用 private 构造器把这个意图表达清楚
        private Answers() {
        }

        /**
         * 任务 1 参考答案。
         * 闰年规则两个条件之间是「或」的关系，括号必须加，否则逻辑完全变味。
         */
        public static boolean isLeapYear(int year) {
            return (year % 4 == 0 && year % 100 != 0) || year % 400 == 0;
        }

        /**
         * 任务 2 参考答案。
         * 用 StringBuilder 逐行拼接，避免行内多次 += 产生中间对象。
         */
        public static void printMultiplicationTable() {
            for (int i = 1; i <= 9; i++) {
                StringBuilder line = new StringBuilder();
                for (int j = 1; j <= i; j++) {
                    line.append(j).append('x').append(i).append('=').append(i * j);
                    if (j < i) {
                        line.append("  ");
                    }
                }
                System.out.println(line);
            }
        }

        /**
         * 任务 3 参考答案。
         * 排序后重复元素相邻，用一个 size 指针记录「已写入的有效长度」，最后截断。
         * 这种「原地去重 + 截断」的套路在算法题里非常常见。
         */
        public static int[] dedupAndSort(int[] arr) {
            if (arr == null || arr.length == 0) {
                return new int[0];
            }
            int[] sorted = Arrays.copyOf(arr, arr.length); // 不改调用方传进来的数组，避免副作用
            Arrays.sort(sorted);
            int[] buffer = new int[sorted.length];
            int size = 0;
            for (int value : sorted) {
                // size == 0 时不能说 buffer[-1]，必须先判空
                if (size == 0 || buffer[size - 1] != value) {
                    buffer[size] = value;
                    size++;
                }
            }
            return Arrays.copyOf(buffer, size);
        }

        /**
         * 任务 4 参考答案。
         * 注意 trim 之后再 split("\\s+")，否则开头空格会产生一个空串元素。
         */
        public static String reverseWords(String sentence) {
            if (sentence == null || sentence.isBlank()) {
                return "";
            }
            String[] words = sentence.strip().split("\\s+");
            StringBuilder sb = new StringBuilder();
            for (int i = words.length - 1; i >= 0; i--) {
                sb.append(words[i]);
                if (i > 0) {
                    sb.append(' ');
                }
            }
            return sb.toString();
        }

        /**
         * 任务 5 参考答案。
         * 递归版直观但复杂度 O(2^n)；如果 n 较大，改成循环或用数组缓存（记忆化）。
         */
        public static long fibonacci(int n) {
            if (n < 0) {
                throw new IllegalArgumentException("n 不能为负：" + n);
            }
            if (n <= 1) {
                return n;
            }
            return fibonacci(n - 1) + fibonacci(n - 2);
        }

        /**
         * 任务 6 参考答案。
         * 转置的关键是「新矩阵的列数 = 原矩阵的行数」，赋值时下标互换。
         */
        public static int[][] transpose(int[][] matrix) {
            if (matrix == null || matrix.length == 0 || matrix[0].length == 0) {
                return new int[0][0];
            }
            int rows = matrix.length;
            int cols = matrix[0].length;
            int[][] result = new int[cols][rows];
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < cols; j++) {
                    result[j][i] = matrix[i][j];
                }
            }
            return result;
        }
    }
}
