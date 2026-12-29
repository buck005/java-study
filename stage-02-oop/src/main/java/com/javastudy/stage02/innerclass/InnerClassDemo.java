package com.javastudy.stage02.innerclass;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * 【本节目标】
 * 1. 分清四种内部类：成员内部类、静态内部类、局部内部类、匿名内部类，知道各自的使用场景与语法。
 * 2. 理解内部类为什么能访问外部类的 private 成员，以及静态内部类为什么访问不了外部实例字段。
 * 3. 看到匿名内部类被 Lambda / 方法引用简化后的样子，理解 Lambda 就是「函数式接口的匿名实现」的语法糖。
 *
 * 【阅读顺序】
 * 先看类体里的 MemberInner 与 StaticInner 定义，再依次跑 demoMemberInner -> demoStaticInner ->
 * demoLocalInner -> demoAnonymousInner -> demoLambdaInstead。
 *
 * 【观察点】
 * - 成员内部类的实例化语法：outer.new MemberInner()，这是 Java 独有的写法。
 * - 局部内部类只能用 effectively final 的局部变量。
 * - 匿名内部类 + Lambda 两种写法的对比，代码量差多少。
 */
public class InnerClassDemo {

    // 外部类的静态字段：静态内部类、成员内部类都能访问
    private static String outerStaticField = "外部类的静态字段";
    // 外部类的实例字段：只有成员内部类（持有外部实例）能直接访问
    private final String outerField;
    private int counter = 0;

    InnerClassDemo(String outerField) {
        this.outerField = outerField;
    }

    /**
     * 成员内部类：没有 static 修饰，每个实例都隐式持有一个外部类实例（Outer.this）。
     * 所以它可以直接读写外部类的实例字段，代价是必须依附于一个外部对象。
     */
    class MemberInner {
        void show() {
            counter++; // 等价于 InnerClassDemo.this.counter++
            System.out.println("成员内部类看到外部实例字段：" + outerField);
            System.out.println("成员内部类也能访问外部静态字段：" + outerStaticField + "，并修改了 counter = " + counter);
            System.out.println("显式引用外部实例：InnerClassDemo.this.counter = " + InnerClassDemo.this.counter);
        }
    }

    /**
     * 静态内部类：用 static 修饰，不持有外部实例，所以不能访问 outerField（实例字段）。
     * 它本质上就是一个「挂在外部类命名空间下的普通类」，是最推荐的内部类写法（不会导致外部类无法回收）。
     */
    static class StaticInner {
        private final String label;

        StaticInner(String label) {
            this.label = label;
        }

        void show() {
            System.out.println("静态内部类 label = " + label + "，可以直接 new，不依赖外部实例");
            System.out.println("它能访问外部静态成员：" + outerStaticField);
            // 下面这行会编译报错，因为静态内部类没有外部实例：
            // System.out.println(outerField);
        }
    }

    public static void run() {
        demoMemberInner();
        demoStaticInner();
        demoLocalInner();
        demoAnonymousInner();
        demoLambdaInstead();
    }

    private static void demoMemberInner() {
        System.out.println("--- 成员内部类 ---");
        InnerClassDemo outer = new InnerClassDemo("外部实例字段的值");
        // 语法是 外部实例.new 内部类()，不能 new InnerClassDemo.MemberInner()
        InnerClassDemo.MemberInner inner = outer.new MemberInner();
        inner.show();

        // 再创建一个外部实例，它的 MemberInner 看到的是另一份 outerField，两者互不影响
        InnerClassDemo anotherOuter = new InnerClassDemo("另一个外部实例");
        anotherOuter.new MemberInner().show();
        System.out.println("提醒：成员内部类会持有外部实例引用，容易造成内存泄漏，非必要优先用静态内部类。");
    }

    private static void demoStaticInner() {
        System.out.println("--- 静态内部类 ---");
        // 直接用 外部类.内部类 的方式 new，和普通类一样
        InnerClassDemo.StaticInner inner = new InnerClassDemo.StaticInner("独立标签");
        inner.show();
        System.out.println("JDK 里常见例子：Map.Entry、Builder 模式里的 static class Builder。");
    }

    private static void demoLocalInner() {
        System.out.println("--- 局部内部类 ---");
        // 定义在方法内部的类，只能在这个方法里使用，作用域最小
        final String localVariable = "方法内的局部变量";
        int effectivelyFinal = 42; // 没被重新赋值，等价于 final

        class LocalInner {
            void show() {
                // 局部内部类只能访问 effectively final 的局部变量（因为要被复制到内部类对象里）
                System.out.println("局部内部类访问局部变量：" + localVariable + " / " + effectivelyFinal);
            }
        }

        new LocalInner().show();
        System.out.println("实际项目很少写局部内部类，更多是「方法内 new 一个匿名类」，理解作用域即可。");
    }

    private static void demoAnonymousInner() {
        System.out.println("--- 匿名内部类 ---");

        // 匿名内部类 = 定义类 + 创建实例一步完成，类名由编译器生成（如 InnerClassDemo$1）
        Comparator<String> byLength = new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return Integer.compare(a.length(), b.length());
            }
        };

        List<String> words = new java.util.ArrayList<>(Arrays.asList("bbb", "a", "cc"));
        words.sort(byLength);
        System.out.println("按长度排序：" + words);

        // 另一个经典用法：临时实现 Runnable
        Runnable task = new Runnable() {
            @Override
            public void run() {
                System.out.println("匿名内部类实现 Runnable，当前线程：" + Thread.currentThread().getName());
            }
        };
        task.run();

        System.out.println("匿名类只能实现一个接口或继承一个类，且不能有构造器（连名字都没有）。");
        System.out.println("匿名类里如果访问外部局部变量，同样要求 effectively final。");
    }

    private static void demoLambdaInstead() {
        System.out.println("--- 用 Lambda 替换匿名内部类 ---");

        // Comparator 是函数式接口（只有一个抽象方法），所以可以用 Lambda 简化
        Comparator<String> byLengthLambda = (a, b) -> Integer.compare(a.length(), b.length());

        // 方法引用还能更短：Comparator.comparingInt 接收一个「取比较键」的函数
        Comparator<String> byLengthMethodRef = Comparator.comparingInt(String::length);

        List<String> words = new java.util.ArrayList<>(Arrays.asList("bbb", "a", "cc"));
        words.sort(byLengthLambda);
        System.out.println("Lambda 排序：" + words);
        words.sort(byLengthMethodRef);
        System.out.println("方法引用排序（结果相同）：" + words);

        // Lambda 版的 Runnable：从 5 行变成 1 行
        Runnable task = () -> System.out.println("Lambda 实现 Runnable，当前线程：" + Thread.currentThread().getName());
        task.run();

        System.out.println("结论：Lambda 只能用于「函数式接口」（只有一个抽象方法的接口）。");
        System.out.println("      Runnable / Comparator / Callable 都是函数式接口，所以能简化；");
        System.out.println("      但如果匿名类重写了多个方法，或者需要自己的字段，Lambda 就做不到，还得用匿名类。");
        System.out.println("阶段 5 会专门讲 Lambda 与函数式接口。");
    }
}
