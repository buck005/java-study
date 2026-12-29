package com.javastudy.stage01.basics;

/**
 * 【本节目标】
 * 1. 掌握方法定义（修饰符 / 返回值 / 参数 / 方法体）、重载、可变参数、递归。
 * 2. 彻底理解「Java 只有值传递」：基本类型传副本，引用类型传的是引用副本，方法内重新赋值不影响外部。
 * 3. 能写出带卫语句、参数校验的清晰方法，知道什么情况下该用递归、什么情况该用循环。
 *
 * 【阅读顺序】
 * demoBasicCall -> demoOverload -> demoVarargs -> demoRecursion -> demoPassByValue。
 *
 * 【观察点】
 * - 重载的调用是根据「编译期参数类型」静态决定的，不是运行时类型。
 * - factorial(20) 会不会溢出（long 也有上限）。
 * - changePrimitive 里改了参数值，外部没变；changeName 改了对象字段，外部变了；reassignPerson 换了引用，外部没变。
 */
public class MethodDemo {

    public static void run() {
        demoBasicCall();
        demoOverload();
        demoVarargs();
        demoRecursion();
        demoPassByValue();
    }

    private static void demoBasicCall() {
        // 方法 = 修饰符 + 返回值类型 + 方法名(参数列表) + 方法体。
        // 和 JS 的区别：Java 方法必须写在类里、必须声明返回值与参数类型，不存在「函数提升」。
        int result = add(3, 4);
        System.out.println("add(3, 4) = " + result);

        // void 表示没有返回值，不能用它赋值
        printBanner("方法调用示例");

        // 返回多个值的常见做法：返回数组 / 对象，或者用一个小类封装（Java 没有元组）
        int[] minMax = minAndMax(new int[]{5, 2, 9, 1});
        System.out.println("最小值 = " + minMax[0] + "，最大值 = " + minMax[1]);
    }

    private static void demoOverload() {
        // 重载（overload）：同一个类里方法名相同、参数列表不同。
        // 编译器根据「实参的静态类型 + 个数」在编译期就选定了调用哪个方法，这叫静态分派。
        System.out.println("sum(1, 2) = " + sum(1, 2));
        System.out.println("sum(1, 2, 3) = " + sum(1, 2, 3));
        System.out.println("sum(1.5, 2.5) = " + sum(1.5, 2.5));

        // 注意：只改返回值类型不构成重载，下面这样写会编译报错（返回类型不参与重载判定）
        // int sum(int a, int b) { return a + b; }

        // int 会优先匹配 sum(int, int)；如果只有 sum(double, double)，会发生「自动提升」也能调用
        System.out.println("字面量 1 和 2 优先匹配 int 版本，这就是重载的静态分派。");

        // 与 JS/TS 对比：JS 没有重载，同名函数后者覆盖前者，只能靠 arguments 或可选参数模拟；
        // Java 的重载是编译期多态，靠方法签名区分。
        System.out.println("greet(\"张三\") -> " + greet("张三"));
        System.out.println("greet(\"张三\", \"早上好\") -> " + greet("张三", "早上好"));
    }

    private static void demoVarargs() {
        // 可变参数 String... 本质是 String[]，所以既能传多个值，也能直接传数组
        System.out.println("sumAll() = " + sumAll() + "（不传参数时是空数组，不是 null）");
        System.out.println("sumAll(1, 2, 3) = " + sumAll(1, 2, 3));
        System.out.println("sumAll(new int[]{4, 5, 6}) = " + sumAll(new int[]{4, 5, 6}));

        // 可变参数必须放在参数列表最后，且一个方法只能有一个
        System.out.println(join("-", "a", "b", "c"));

        // 坑：显式传 null 时，形参会是 null 而不是空数组，for-each 会 NPE
        try {
            sumAll((int[]) null);
        } catch (NullPointerException e) {
            System.out.println("sumAll(null) 会 NPE，所以方法内部要判空，或者约定调用方不传 null");
        }
    }

    private static void demoRecursion() {
        // 递归三要素：① 明确的终止条件 ② 每次递归规模变小 ③ 结果通过返回值向上合并
        System.out.println("5! = " + factorial(5));
        System.out.println("20! = " + factorial(20) + "（long 还能装下，21! 就溢出了）");

        // 递归求斐波那契：写法最直观，但存在大量重复计算，复杂度是 O(2^n)
        System.out.println("fib(10) = " + fibonacci(10));

        // 同样的结果，迭代版本是 O(n)，生产代码优先选它
        System.out.println("fibIterative(10) = " + fibIterative(10));
        System.out.println("对比：n 稍大（比如 40）时递归会明显变慢，因为同一个 fib(k) 被算了几十次。");

        // 递归一定要有出口，否则 StackOverflowError（栈溢出），而且这个错误很难优雅恢复
        System.out.println("提醒：递归深度受栈大小限制，默认几千层就会 StackOverflowError。");
    }

    private static void demoPassByValue() {
        // Java 只有值传递：方法拿到的是实参的「副本」。
        // 基本类型的副本就是数值本身，所以改副本不影响外部。
        int primitive = 10;
        changePrimitive(primitive);
        System.out.println("changePrimitive 之后 primitive = " + primitive + "（没变）");

        // 引用类型的副本是「引用的拷贝」，它和外部变量指向同一个对象，
        // 所以通过这个引用修改对象内容，外部能看到。
        Person person = new Person("张三");
        changeName(person);
        System.out.println("changeName 之后 person = " + person + "（内容变了）");

        // 但如果方法内把形参指向一个新对象，只是让副本改指向别处，外部变量不受影响。
        reassignPerson(person);
        System.out.println("reassignPerson 之后 person = " + person + "（引用没变）");

        int[] array = {1, 2, 3};
        changeArrayElement(array);
        System.out.println("changeArrayElement 之后 array[0] = " + array[0] + "（内容变了）");
        reassignArray(array);
        System.out.println("reassignArray 之后 array[0] = " + array[0] + "（引用没变）");

        System.out.println("一句话记忆：Java 传的是钥匙的备份，不是房子的备份；换钥匙不影响原主人，但进屋搬东西大家都看得见。");
        System.out.println("与 JS 对照：JS 对象也是「按值传递引用」，行为一致，所以这一条你其实已经在用了。");
    }

    // ---------------- 被调用的方法 ----------------

    private static int add(int a, int b) {
        return a + b;
    }

    private static void printBanner(String title) {
        System.out.println("-------- " + title + " --------");
    }

    private static int[] minAndMax(int[] numbers) {
        if (numbers == null || numbers.length == 0) {
            throw new IllegalArgumentException("数组不能为空");
        }
        int min = numbers[0];
        int max = numbers[0];
        for (int number : numbers) {
            if (number < min) {
                min = number;
            }
            if (number > max) {
                max = number;
            }
        }
        return new int[]{min, max};
    }

    // 三个同名的 sum 构成重载，参数列表（类型/个数）不同
    private static int sum(int a, int b) {
        return a + b;
    }

    private static int sum(int a, int b, int c) {
        return a + b + c;
    }

    private static double sum(double a, double b) {
        return a + b;
    }

    private static String greet(String name) {
        return "你好，" + name;
    }

    private static String greet(String name, String greeting) {
        return greeting + "，" + name;
    }

    private static int sumAll(int... numbers) {
        if (numbers == null) {
            throw new NullPointerException("numbers 不能为 null");
        }
        int total = 0;
        for (int number : numbers) {
            total += number;
        }
        return total;
    }

    private static String join(String separator, String... parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(separator);
            }
            sb.append(parts[i]);
        }
        return "拼接结果：" + sb;
    }

    private static long factorial(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("阶乘不接受负数：" + n);
        }
        // 终止条件必须放在最前面，且一定能被触发，否则就是无限递归
        if (n <= 1) {
            return 1;
        }
        return n * factorial(n - 1);
    }

    private static long fibonacci(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("n 不能为负：" + n);
        }
        if (n <= 1) {
            return n;
        }
        return fibonacci(n - 1) + fibonacci(n - 2);
    }

    private static long fibIterative(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("n 不能为负：" + n);
        }
        long previous = 0;
        long current = 1;
        for (int i = 0; i < n; i++) {
            long next = previous + current;
            previous = current;
            current = next;
        }
        return previous;
    }

    private static void changePrimitive(int value) {
        value = 999; // 只改了形参副本
    }

    private static void changeName(Person person) {
        person.name = "李四"; // 通过引用副本改对象内部状态，外部可见
    }

    private static void reassignPerson(Person person) {
        person = new Person("王五"); // 形参改指向新对象，外部引用不变
        System.out.println("  reassignPerson 内部 person = " + person);
    }

    private static void changeArrayElement(int[] array) {
        array[0] = 100;
    }

    private static void reassignArray(int[] array) {
        array = new int[]{9, 9, 9};
        System.out.println("  reassignArray 内部 array = " + java.util.Arrays.toString(array));
    }

    /**
     * 演示用的极简 JavaBean。
     * 这里故意用 public 字段，是为了聚焦「值传递」；阶段 2 会改成 private + getter/setter 的封装写法。
     */
    public static class Person {
        public String name;

        public Person(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return "Person{name='" + name + "'}";
        }
    }
}
