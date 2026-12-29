package com.javastudy.stage01;

import com.javastudy.stage01.basics.ArrayDemo;
import com.javastudy.stage01.basics.FlowControlDemo;
import com.javastudy.stage01.basics.MethodDemo;
import com.javastudy.stage01.basics.OperatorDemo;
import com.javastudy.stage01.basics.StringBasicDemo;
import com.javastudy.stage01.basics.VariableDemo;
import com.javastudy.stage01.practice.Stage01Practice;

import java.util.Arrays;

/**
 * 【本节目标】
 * 阶段 1 的唯一入口：按「变量 -> 运算符 -> 流程控制 -> 数组 -> 方法 -> 字符串 -> 练习」的顺序
 * 依次运行 6 个 Demo 和 1 份参考答案，让你在一轮输出里建立完整的语法地图。
 *
 * 【阅读顺序】
 * 从上往下按「步骤」跑，每跑完一个步骤就回到对应的 Demo 类读注释；
 * 最后一步是练习，请先打开 practice/Stage01Practice.java 自己写 TODO，再回来对照。
 *
 * 【观察点】
 * - 每个 ===== 分节标题之间的输出属于不同的知识点，不要混着看。
 * - 凡是打印出「和直觉不同」的地方（溢出、整除、== 比较、值传递），都是后面的高频考点。
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("===== 步骤 1：变量与数据类型 =====");
        VariableDemo.run();

        System.out.println();
        System.out.println("===== 步骤 2：运算符 =====");
        OperatorDemo.run();

        System.out.println();
        System.out.println("===== 步骤 3：流程控制 =====");
        FlowControlDemo.run();

        System.out.println();
        System.out.println("===== 步骤 4：数组 =====");
        ArrayDemo.run();

        System.out.println();
        System.out.println("===== 步骤 5：方法、重载、递归、值传递 =====");
        MethodDemo.run();

        System.out.println();
        System.out.println("===== 步骤 6：字符串入门 =====");
        StringBasicDemo.run();

        System.out.println();
        System.out.println("===== 步骤 7：动手任务参考答案 =====");
        System.out.println("提示：请先打开 practice/Stage01Practice.java，自己把 6 个 TODO 写完，再对照下面的输出。");

        System.out.println("任务 1 判断闰年：2024 -> " + Stage01Practice.Answers.isLeapYear(2024)
                + "，1900 -> " + Stage01Practice.Answers.isLeapYear(1900)
                + "，2000 -> " + Stage01Practice.Answers.isLeapYear(2000));

        System.out.println("任务 2 打印九九乘法表：");
        Stage01Practice.Answers.printMultiplicationTable();

        int[] numbers = {3, 1, 3, 5, 1, 9};
        System.out.println("任务 3 数组去重并排序：" + Arrays.toString(numbers) + " -> "
                + Arrays.toString(Stage01Practice.Answers.dedupAndSort(numbers)));

        System.out.println("任务 4 单词反转：\"hello world from java\" -> \""
                + Stage01Practice.Answers.reverseWords("hello world from java") + "\"");

        System.out.println("任务 5 递归斐波那契：fib(10) = " + Stage01Practice.Answers.fibonacci(10));

        int[][] matrix = {{1, 2, 3}, {4, 5, 6}};
        System.out.println("任务 6 二维数组转置：" + Arrays.deepToString(matrix) + " -> "
                + Arrays.deepToString(Stage01Practice.Answers.transpose(matrix)));

        System.out.println();
        System.out.println("===== 本节小结 =====");
        System.out.println("1. 8 种基本类型位数固定；整数除法会截断，取模结果的符号跟随被除数；整数溢出静默回绕。");
        System.out.println("2. Java 的条件必须是 boolean，不存在 JS 的真值/假值；switch 表达式不会穿透且必须穷尽。");
        System.out.println("3. 数组是对象、长度固定；传参传的是引用副本：改内容可见、换引用不可见（Java 只有值传递）。");
        System.out.println("4. String 不可变、字面量进常量池，比较内容永远用 equals；循环拼接用 StringBuilder。");
        System.out.println("5. 手写代码前先想清楚「边界输入」：空数组、null、负数、重复元素、连续空格。");

        System.out.println();
        System.out.println("===== 下一步该做什么 =====");
        System.out.println("1. 把 practice/Stage01Practice.java 的 6 个 TODO 全部自己写一遍（不要抄答案），对不上再回来读。");
        System.out.println("2. 回看 README.md 末尾的自测题，能不看笔记讲清楚再进入下一阶段。");
        System.out.println("3. 进入阶段 2（stage-02-oop）：从「类与对象、封装」开始，把这一阶段散落的方法收进类里。");
    }
}
