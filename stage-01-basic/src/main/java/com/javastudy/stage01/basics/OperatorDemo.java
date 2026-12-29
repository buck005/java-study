package com.javastudy.stage01.basics;

/**
 * 【本节目标】
 * 1. 掌握算术、自增自减、关系、逻辑、位运算、三元、instanceof 的语义与优先级陷阱。
 * 2. 记住两个前端最容易翻车的点：整数除法截断、取模结果符号跟着被除数。
 * 3. 理解逻辑短路（&& / ||）与位运算（& / |）在副作用上的区别，并会用模式匹配版 instanceof。
 *
 * 【阅读顺序】
 * run() 里按 demoArithmetic -> demoIncrement -> demoRelationalAndLogical -> demoBitwise ->
 * demoTernary -> demoInstanceof 的顺序读；每个方法内部先看注释再看打印结果。
 *
 * 【观察点】
 * - 7 / 2 为什么是 3、-7 % 2 为什么是 -1（JS 也是这个规则）。
 * - k = k++ 之后 k 为什么还是 5。
 * - 短路与 / 非短路与执行时，sideEffect 方法被调用的次数。
 * - instanceof 模式匹配后，变量 s 可以在这个 if 里直接使用。
 */
public class OperatorDemo {

    // 用来观察「表达式有没有被求值」的计数器
    private static int sideEffectCalls = 0;

    public static void run() {
        demoArithmetic();
        demoIncrement();
        demoRelationalAndLogical();
        demoBitwise();
        demoTernary();
        demoInstanceof();
    }

    private static void demoArithmetic() {
        int a = 7;
        int b = 2;

        System.out.println("7 / 2 = " + (a / b) + "（两个 int 相除，结果直接截断小数，不是 3.5）");
        System.out.println("7 % 2 = " + (a % b));
        System.out.println("7.0 / 2 = " + (7.0 / b) + "（只要有一边是浮点，就按浮点算）");
        System.out.println("1 / 3 = " + (1 / 3) + "（前端写惯 Math.floor，这里最容易得到意料之外的 0）");

        // 取模的符号只跟被除数有关，结果一定满足 a == (a / b) * b + (a % b)
        System.out.println("-7 / 2 = " + (-7 / 2) + "（整数除法向 0 取整，不是向下取整）");
        System.out.println("-7 % 2 = " + (-7 % 2) + "（余数符号跟随被除数）");
        System.out.println("7 % -2 = " + (7 % -2));
        System.out.println("-7 % -2 = " + (-7 % -2));

        // 浮点除零不会抛异常，得到 Infinity / NaN；整数除零才抛，且必须在运行时才会暴露
        double positiveInfinity = 1.0 / 0;
        double nan = 0.0 / 0;
        System.out.println("1.0 / 0 = " + positiveInfinity + "，0.0 / 0 = " + nan);

        int zero = 0; // 故意用变量而不是字面量 0，避免被当成常量表达式处理
        try {
            System.out.println(1 / zero);
        } catch (ArithmeticException e) {
            System.out.println("整数除以 0 抛 ArithmeticException：" + e.getMessage());
        }

        // 优先级与 JS 基本一致，但不要依赖记忆，复杂表达式一律加括号
        System.out.println("1 + 2 * 3 = " + (1 + 2 * 3) + "，(1 + 2) * 3 = " + ((1 + 2) * 3));
        System.out.println("Java 没有 ** 幂运算符，要写 Math.pow(2, 10) = " + Math.pow(2, 10));
    }

    private static void demoIncrement() {
        int i = 5;
        System.out.println("i++ 表达式的值 = " + (i++) + "，之后 i = " + i + "（先取值，再自增）");

        int j = 5;
        System.out.println("++j 表达式的值 = " + (++j) + "，之后 j = " + j + "（先自增，再取值）");

        int k = 5;
        k = k++; // 坑：先把旧值 5 赋回 k，再自增到 6，赋值又把 6 覆盖成 5
        System.out.println("执行 k = k++ 之后 k = " + k + "（结果仍是 5，和很多人直觉不同）");

        // 字符串拼接里的自增：从左到右求值，括号有没有非常关键
        int m = 1;
        System.out.println("m=" + m + ", m++=" + (m++) + ", m=" + m);

        // 复合赋值隐含强制转换：s += 1 等价于 s = (short)(s + 1)，而不是 s = s + 1
        short s = 32767;
        s += 1;
        System.out.println("short 32767 += 1 -> " + s + "（复合赋值自带强转，于是回绕成最小值）");
    }

    private static void demoRelationalAndLogical() {
        // Java 没有 === 和 !==：== 对基本类型比值，对引用类型比地址，这正是后面必须用 equals 的原因
        System.out.println("1 == 1.0 -> " + (1 == 1.0) + "（数值会先做类型提升，再做比较）");
        System.out.println("'a' < 'b' -> " + ('a' < 'b') + "（char 比的是码点）");

        // 逻辑运算符要求两边都是 boolean：if (1) 在 Java 里是编译错误，不存在 JS 的「真值」概念
        sideEffectCalls = 0;
        System.out.println("false && sideEffect(true) = " + (false && sideEffect(true))
                + "，副作用调用次数 = " + sideEffectCalls + "（左边已 false，右边不执行）");

        sideEffectCalls = 0;
        System.out.println("true || sideEffect(false) = " + (true || sideEffect(false))
                + "，副作用调用次数 = " + sideEffectCalls + "（左边已 true，右边不执行）");

        // 单个 & / | 对 boolean 也合法，但不会短路，两边一定都算
        sideEffectCalls = 0;
        System.out.println("false & sideEffect(true) = " + (false & sideEffect(true))
                + "，副作用调用次数 = " + sideEffectCalls + "（非短路，右边照样执行）");

        // 实战意义：if (obj != null && obj.getName() != null) 之所以安全，就是靠短路
        String text = null;
        System.out.println("text != null && text.isBlank() -> " + (text != null && text.isBlank())
                + "（短路救了这次 NPE）");
        System.out.println("注意：短路顺序写反成 text.isBlank() && text != null 就会直接 NPE。");
    }

    private static void demoBitwise() {
        // 位运算在前端少见，但看 JDK / 框架源码时会天天遇到（HashMap 的位扰动、权限位、状态位）
        int x = 0b1100; // 12
        int y = 0b1010; // 10
        System.out.println("x = " + x + "，y = " + y);
        System.out.println("x & y = " + (x & y) + "（按位与，都是 1 才为 1）");
        System.out.println("x | y = " + (x | y) + "（按位或）");
        System.out.println("x ^ y = " + (x ^ y) + "（按位异或，可用来做「只出现一次」这类题）");
        System.out.println("~x = " + (~x) + "（按位取反，结果是 -(x+1)）");
        System.out.println("x << 2 = " + (x << 2) + "（左移 = 乘 2 的 n 次方）");
        System.out.println("-1 >> 1 = " + (-1 >> 1) + "（算术右移，符号位补 1，所以一直是 -1）");
        System.out.println("-1 >>> 1 = " + (-1 >>> 1) + "（无符号右移，高位补 0，变成最大正数）");

        // 位移距离会先对 32（int）或 64（long）取模，所以 x << 33 实际等价于 x << 1
        System.out.println("x << 33 与 x << 1 相等？" + ((x << 33) == (x << 1)));

        // 典型用法一：用位做权限/开关，一个 int 存多个布尔
        final int READ = 1;       // 0001
        final int WRITE = 1 << 1; // 0010
        final int EXECUTE = 1 << 2; // 0100
        int permission = READ | WRITE;
        System.out.println("权限 = " + Integer.toBinaryString(permission)
                + "，有读权限？" + ((permission & READ) != 0)
                + "，有执行权限？" + ((permission & EXECUTE) != 0));

        // 典型用法二：快速判断奇偶、除以 2，比 % 和 / 快（现代 JIT 会优化，但源码里这么写是为了表意）
        System.out.println("7 & 1 = " + (7 & 1) + "（1 表示奇数），7 >> 1 = " + (7 >> 1) + "（等于 7 / 2）");
    }

    private static void demoTernary() {
        int score = 59;
        String result = score >= 60 ? "及格" : "不及格";
        System.out.println("score=" + score + " -> " + result);

        // JS 里常用 a || b 做默认值，Java 不行：类型要求两边兼容，而且空值判断要用 != null
        String name = null;
        String showName = name != null ? name : "匿名用户";
        System.out.println("默认值写法：" + showName + "（Java 没有 ?? 和 ||=，三元是最直接的替代）");

        // 三元表达式有「类型提升」：一边是 Integer、一边是 int 时，会先把 Integer 拆箱
        Integer boxed = null;
        boolean condition = true;
        try {
            int dangerous = condition ? boxed : 0; // 这里会对 null 拆箱
            System.out.println(dangerous);
        } catch (NullPointerException e) {
            System.out.println("三元里混用 Integer 与 int 会触发自动拆箱，null 时直接 NPE");
        }

        // 嵌套三元可读性差，超过两层请改 if/else 或 switch 表达式
        int level = 2;
        String label = level == 1 ? "低" : level == 2 ? "中" : "高";
        System.out.println("嵌套三元 level=" + level + " -> " + label + "（真实项目里请换成 switch 表达式）");
    }

    private static void demoInstanceof() {
        Object text = "Java";
        // 传统写法：先判断再强转，两处都要写类型名，容易写错
        if (text instanceof String) {
            String casted = (String) text;
            System.out.println("传统 instanceof + 强转：" + casted.toUpperCase());
        }

        // 模式匹配写法（JDK 16+ 正式特性）：判断成立时直接把值绑定给变量 s，作用域被限制在 if 内
        if (text instanceof String s && !s.isBlank()) {
            System.out.println("模式匹配 instanceof 直接使用变量 s：" + s.toUpperCase() + "，长度 " + s.length());
        }

        // 和 JS 的 typeof / Array.isArray 对比：
        // typeof 只能判断原始类型（对象全是 "object"），instanceof 判断「是不是某个类（含父类、接口）」的实例
        Object number = 42; // 自动装箱成 Integer
        System.out.println("number instanceof Integer -> " + (number instanceof Integer));
        System.out.println("number instanceof Number -> " + (number instanceof Number)
                + "（Integer 是 Number 的子类，所以也成立）");
        System.out.println("number instanceof Comparable -> " + (number instanceof Comparable)
                + "（接口同样可以用 instanceof 判断）");
        System.out.println("text instanceof Integer -> " + (text instanceof Integer) + "（类型不匹配就是 false，不会抛异常）");
    }

    /**
     * 专门用来观察「右边有没有被求值」的方法，每调用一次计数加一。
     */
    private static boolean sideEffect(boolean value) {
        sideEffectCalls++;
        System.out.println("    sideEffect(" + value + ") 被调用了");
        return value;
    }
}
