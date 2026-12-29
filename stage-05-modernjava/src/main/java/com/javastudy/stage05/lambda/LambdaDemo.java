package com.javastudy.stage05.lambda;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.BinaryOperator;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntBinaryOperator;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * 【本节目标】
 * 1. 明白 Java 里「函数」不是一等公民：函数必须寄居在一个「只有一个抽象方法」的接口上，即函数式接口。
 * 2. 会自定义函数式接口（@FunctionalInterface），并使用接口的默认方法与静态方法。
 * 3. 会用四大内置接口 Function / Consumer / Supplier / Predicate 及其常见变体，知道什么时候用哪个。
 * 4. 会写四种方法引用与构造器引用，并判断一段 Lambda 能否简写。
 * 5. 看清 Lambda 与匿名内部类的本质差异：this 指向、编译产物、变量捕获规则。
 *
 * 【阅读顺序】
 * customFunctionalInterface -> builtInInterfaces -> methodReferences -> lambdaVsAnonymous -> variableCapture
 *
 * 【观察点】
 * - Lambda 里打印 this，得到的是「外层对象」，不是 Lambda 自己（Lambda 没有自己的 this）。
 * - 被 Lambda 捕获的局部变量必须 effectively final；取消注释改一下 base 就会编译失败。
 * - 方法引用只是 Lambda 的语法糖，能用 `类::方法` 就优先用它，可读性更好。
 */
public class LambdaDemo {

    public static void run() {
        System.out.println("[1] 自定义函数式接口");
        customFunctionalInterface();
        System.out.println("[2] 四大内置函数式接口及其变体");
        builtInInterfaces();
        System.out.println("[3] 方法引用与构造器引用");
        methodReferences();
        System.out.println("[4] Lambda 与匿名内部类的区别");
        lambdaVsAnonymous();
        System.out.println("[5] 变量捕获与 effectively final");
        variableCapture();
    }

    /**
     * 自定义函数式接口。
     *
     * 为什么 Java 要绕这么一圈？因为 JVM 层面的「类型」只有类与接口，没有函数类型。
     * 所以「把函数当参数传」只能落成「传一个实现了某接口的对象」，而这个接口恰好只有一个抽象方法，
     * 编译器就能把 `(a, b) -> a + b` 推断成它的实现——这就是 Lambda 的全部秘密。
     */
    @FunctionalInterface
    interface Calculator {

        // 唯一的抽象方法：决定了 Lambda 的参数列表与返回值
        int apply(int a, int b);

        /**
         * 默认方法：接口可以有方法体，实现类不强制重写。
         * 函数式接口加多少默认方法都仍然是函数式接口，因为判定标准只是「抽象方法只有一个」。
         */
        default Calculator andThenPrint(Consumer<Integer> printer) {
            // 这里返回的是一个新的 Lambda，它捕获了当前接口实例（this）与 printer
            return (a, b) -> {
                int result = apply(a, b);
                printer.accept(result);
                return result;
            };
        }

        /**
         * 静态方法：相当于把工厂方法放进接口内部，比再单独写一个 CalculatorFactory 类更内聚。
         * 与 JS 对照：类似给对象挂 `Calculator.plus = () => ...` 这样的静态属性。
         */
        static Calculator plus() {
            return (a, b) -> a + b;
        }

        static Calculator multiply() {
            return (a, b) -> a * b;
        }
    }

    private static void customFunctionalInterface() {
        Calculator plus = Calculator.plus();
        Calculator multiply = (a, b) -> a * b;

        System.out.println("  plus.apply(2, 3) = " + plus.apply(2, 3));
        System.out.println("  multiply.apply(2, 3) = " + multiply.apply(2, 3));

        System.out.println("  默认方法链式调用：");
        plus.andThenPrint(r -> System.out.println("    结果被 Consumer 消费：" + r)).apply(10, 5);

        // 为什么要加 @FunctionalInterface：
        // 它是给编译器看的约束，一旦接口里出现第二个抽象方法就立刻编译失败，
        // 防止别人后来加方法把已有 Lambda 全搞坏。不是必需的，但团队代码应该加。
        //
        // 与 TS 对照：`type Calc = (a: number, b: number) => number` 只是一个类型别名，运行时不存在；
        // Java 的函数式接口是真实存在的类型，可以被反射读取、可以 new 匿名类、可以出现在 API 签名里。
    }

    private static void builtInInterfaces() {
        // Function<T,R>：T -> R，对照 TS 的 (t: T) => R
        Function<String, Integer> length = String::length;
        Function<Integer, Integer> square = x -> x * x;
        Function<Integer, Integer> plusOne = x -> x + 1;
        System.out.println("  Function：\"hello\".length = " + length.apply("hello"));
        System.out.println("  Function.andThen（先平方再加一）：" + square.andThen(plusOne).apply(3) + "，注意从内到外按书写顺序执行");
        System.out.println("  Function.compose（先加一再平方）：" + square.compose(plusOne).apply(3));

        // Consumer<T>：T -> void，只进不出，典型用途是打印、写库、发消息
        Consumer<String> printer = s -> System.out.println("    Consumer1 收到：" + s);
        Consumer<String> upperPrinter = s -> System.out.println("    Consumer2 收到：" + s.toUpperCase());
        printer.andThen(upperPrinter).accept("buy now");

        // Supplier<T>：() -> T，延迟生产，典型用途是工厂、默认值、懒加载
        Supplier<List<String>> listFactory = ArrayList::new;
        List<String> created = listFactory.get();
        created.add("a");
        System.out.println("  Supplier 造出的集合：" + created);

        // Predicate<T>：T -> boolean，典型用途是 filter 的入参
        Predicate<String> isLong = s -> s.length() > 4;
        Predicate<String> startsWithJ = s -> s.startsWith("j");
        System.out.println("  Predicate.test(\"java\") 是否长单词 = " + isLong.test("java"));
        System.out.println("  Predicate.or 组合结果 = " + isLong.or(startsWithJ).test("java"));
        System.out.println("  Predicate.negate 取反结果 = " + isLong.negate().test("java"));

        // 常见变体：
        // BiXxx：入参两个；UnaryOperator/BinaryOperator：入参与返回值同类型；
        // 基本类型专用版本（IntPredicate、ToIntFunction、IntBinaryOperator…）用来避免装箱拆箱
        BiFunction<String, Integer, String> repeat = (s, n) -> s.repeat(n);
        UnaryOperator<String> trim = String::trim;
        BinaryOperator<Integer> max = Integer::max;
        IntBinaryOperator intAdd = (a, b) -> a + b;
        System.out.println("  BiFunction 重复拼接：" + repeat.apply("ab", 3));
        System.out.println("  UnaryOperator 去空格：[" + trim.apply("  x  ") + "]");
        System.out.println("  BinaryOperator 取大值：" + max.apply(3, 9));
        System.out.println("  IntBinaryOperator（全程无装箱）：" + intAdd.applyAsInt(1, 2));

        // 选型口诀：有进有出用 Function，只进不出用 Consumer，只出不进用 Supplier，
        // 只判断真假用 Predicate；不要为了「通用」到处用 Function<Object, Object>，那等于放弃类型检查。
    }

    /** 供构造器引用演示用的普通类（也想说明：很多场景用 record 更省事，见 RecordDemo） */
    static class Person {
        private final String name;
        private final int age;

        Person(String name, int age) {
            this.name = name;
            this.age = age;
        }

        String name() {
            return name;
        }

        int age() {
            return age;
        }

        @Override
        public String toString() {
            return "Person(" + name + ", " + age + ")";
        }
    }

    private static void methodReferences() {
        // 1) 静态方法引用：类::静态方法。Lambda 的参数正好是静态方法的参数
        Function<String, Integer> lambdaParse = s -> Integer.parseInt(s);
        Function<String, Integer> staticRef = Integer::parseInt;
        System.out.println("  静态方法引用：lambda=" + lambdaParse.apply("42") + "，引用=" + staticRef.apply("42"));

        // 2) 绑定对象的实例方法引用：对象::实例方法，方法参数只剩「方法的参数」
        String prefix = "Java";
        Predicate<String> boundRef = prefix::startsWith;
        Supplier<String> boundNoArg = prefix::toUpperCase;
        System.out.println("  绑定对象引用：\"JavaDev\".startsWith = " + boundRef.test("JavaDev")
                + "，toUpperCase = " + boundNoArg.get());

        // 3) 类::实例方法：第一个参数当「接收者」，其余参数当方法参数
        // 对应的 Lambda 是 s -> s.length()，注意不是静态方法 String.length(s)
        Function<String, Integer> classRef = String::length;
        System.out.println("  类::实例方法：" + classRef.apply("modern java"));

        // 4) 构造器引用：类::new，形参列表由目标函数式接口推断
        Supplier<StringBuilder> sbFactory = StringBuilder::new;
        BiFunction<String, Integer, Person> personFactory = Person::new;
        System.out.println("  构造器引用：" + sbFactory.get().append("sb").toString()
                + "，" + personFactory.apply("张三", 30));

        // 什么时候不能简写：Lambda 里除调用外还有额外逻辑（三元、空判断、类型转换），
        // 或者方法名本身不足以表达意图时，就保留 Lambda，别硬凑方法引用。
    }

    /** 演示 this 指向：Lambda 里没有自己的 this，匿名内部类里有 */
    static class ThisHolder {
        private final String tag = "外部类字段";

        void printWithLambda() {
            Runnable r = () -> System.out.println("    Lambda 里的 this.tag = " + this.tag);
            r.run();
        }

        void printWithAnonymousClass() {
            Runnable r = new Runnable() {
                private final String tag = "匿名类字段";

                @Override
                public void run() {
                    // 这里的 this 是匿名类实例，所以打印出的是「匿名类字段」
                    System.out.println("    匿名类里的 this.tag = " + this.tag);
                }
            };
            r.run();
        }
    }

    private static void lambdaVsAnonymous() {
        ThisHolder holder = new ThisHolder();
        holder.printWithLambda();
        holder.printWithAnonymousClass();

        System.out.println("  结论：Lambda 的 this 指向外层实例，匿名类的 this 指向匿名类实例");
        System.out.println("  其它差别：");
        System.out.println("    1) 编译产物：Lambda 走 invokedynamic，不生成 Xxx$1.class；匿名类会生成独立 class 文件");
        System.out.println("    2) 变量捕获：两者都只能捕获 effectively final 的局部变量，但 Lambda 不能遮蔽外层变量");
        System.out.println("    3) 写法约束：Lambda 只能对应一个抽象方法；匿名类可以重写多个方法、可以有字段");
        System.out.println("    4) 与 JS 对照：箭头函数的 this 也是词法的，这一点 Java 的 Lambda 反而更像 JS 箭头函数");
    }

    private static void variableCapture() {
        int base = 10;
        Function<Integer, Integer> addBase = x -> x + base;
        // base = 20; // 取消注释会编译失败：被 Lambda 捕获的局部变量必须 effectively final
        System.out.println("  捕获基本类型 base = 10，addBase(5) = " + addBase.apply(5));

        String message = "hello";
        Runnable printer = () -> System.out.println("  捕获引用类型变量：" + message);
        printer.run();
        // message = "world"; // 同样不允许，引用也不能改指向

        // 循环里捕获循环变量是经典坑：i 本身在变化，不能直接捕获
        List<Runnable> tasks = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            final int copy = i; // 复制一份不可变的值
            tasks.add(() -> System.out.println("    循环内捕获：" + copy));
        }
        tasks.forEach(Runnable::run);
        // 与 JS 对照：JS 的 let 在 for 循环里每次迭代都会创建新绑定，所以闭包天然拿到当次的值；
        // Java 的循环变量只有一个实例，必须在循环体里手动复制。
        //
        // 为什么必须 effectively final：Lambda 可能比当前方法活得更久（被存进集合、交给别的线程执行），
        // 如果允许后续修改，执行时读到的到底是哪个时刻的值就说不清了。Java 选择直接禁止，规避 JS 里 var 闭包的坑。
        //
        // 注意「effectively final」不等于加了 final 关键字：只要赋值一次之后不再变，编译器就认可。
    }
}
