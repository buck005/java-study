package com.javastudy.stage01.basics;

/**
 * 【本节目标】
 * 1. 记住 Java 的 8 种基本类型、字节数与取值范围，摆脱 JS「一个 number 走天下」的思维。
 * 2. 掌握字面量写法（下划线分组、L / F 后缀）、自动类型提升、强制转换的精度丢失、整数溢出。
 * 3. 理解 var 只是编译期的类型推断语法糖，并分清「字段有默认值 / 局部变量必须先赋值」。
 *
 * 【阅读顺序】
 * 先看 run() 里列出的调用顺序，然后依次读 demoBasicTypes()、demoLiterals()、demoConvert()、
 * demoOverflow()、demoVar()、demoDefaultValue()。
 *
 * 【观察点】
 * - 每种类型占几个字节、char 为什么能直接打印成字母。
 * - (byte) 200 打印出 -56、(int) 3.99 打印出 3、0.1 + 0.2 打印出 0.30000000000000004。
 * - Integer.MAX_VALUE + 1 变成负数（溢出不会报错，这是最危险的一类 bug）。
 * - var 推断出的真实类型（用 getSimpleName 打印）。
 */
public class VariableDemo {

    // 字段（成员变量）：Java 保证类和对象初始化时把它们「归零」，所以不赋值也能直接读
    private static byte fieldByte;
    private static short fieldShort;
    private static int fieldInt;
    private static long fieldLong;
    private static float fieldFloat;
    private static double fieldDouble;
    private static char fieldChar;
    private static boolean fieldBoolean;
    private static String fieldString; // 引用类型默认值是 null，不是空字符串

    public static void run() {
        demoBasicTypes();
        demoLiterals();
        demoConvert();
        demoOverflow();
        demoVar();
        demoDefaultValue();
    }

    private static void demoBasicTypes() {
        // 基本类型共 8 种：4 种整数（byte/short/int/long）+ 2 种小数（float/double）+ char + boolean。
        // 和 JS 最大的不同：它们的位数是规范写死的（跨平台一致），不存在 JS 只有 double 的情况。
        byte b = 127;                  // 8 位有符号：-128 ~ 127
        short s = 32_000;              // 16 位有符号
        int i = 2_000_000_000;         // 32 位有符号，日常最常用
        long l = 9_000_000_000_000_000_000L; // 64 位，字面量必须带 L 后缀
        float f = 3.14F;               // 32 位单精度，字面量必须带 F 后缀
        double d = 3.141592653589793;  // 64 位双精度，小数默认就是 double
        char c = 'A';                  // 16 位无符号，存的是「码点」而不是字符串
        boolean flag = true;

        System.out.println("byte    " + Byte.BYTES + " 字节，范围 " + Byte.MIN_VALUE + " ~ " + Byte.MAX_VALUE + "，示例 " + b);
        System.out.println("short   " + Short.BYTES + " 字节，范围 " + Short.MIN_VALUE + " ~ " + Short.MAX_VALUE + "，示例 " + s);
        System.out.println("int     " + Integer.BYTES + " 字节，范围 " + Integer.MIN_VALUE + " ~ " + Integer.MAX_VALUE + "，示例 " + i);
        System.out.println("long    " + Long.BYTES + " 字节，示例 " + l);
        System.out.println("float   " + Float.BYTES + " 字节，示例 " + f + "（有效数字只有 7 位左右）");
        System.out.println("double  " + Double.BYTES + " 字节，示例 " + d);
        System.out.println("char    " + Character.BYTES + " 字节，范围 0 ~ 65535，示例 " + c + " 的码点是 " + (int) c);
        System.out.println("boolean 大小由 JVM 实现决定（规范未强制），示例 " + flag);

        // 注意：JS 里 'A' 是字符串，Java 里 'A' 是数字 65，可以直接参与算术；
        // 反过来 Java 的 "A" 才是字符串，双引号单引号绝不能混用（单引号放两个字符直接编译报错）。
        System.out.println("'A' + 1 = " + ('A' + 1) + "，转换回字符 = " + (char) ('A' + 1));
    }

    private static void demoLiterals() {
        // 同一个数字可以有四种进制写法，下划线 _ 只是给人看的分组，编译后完全消失
        int decimal = 255;
        int hex = 0xFF;
        int octal = 0377;          // 前导 0 表示八进制，容易看错，新代码不建议用
        int binary = 0b1111_1111;
        long bigNumber = 1_000_000_000L; // 不加 L 会被当成 int，超过 21 亿直接编译报错
        float pi = 3.14F;
        double scientific = 1.5e3; // 1500.0
        char letter = 65;          // char 可以写码点，等价于 'A'
        boolean yes = true;

        System.out.println("255 的四种写法：" + decimal + " / " + hex + " / " + octal + " / " + binary + "，彼此相等 = "
                + (decimal == hex && decimal == octal && decimal == binary));
        System.out.println("1_000_000_000L = " + bigNumber + "，3.14F = " + pi + "，1.5e3 = " + scientific);
        System.out.println("char letter = 65 打印出来是 " + letter + "，boolean 只有 true/false，不能用 1/0 代替");
        System.out.println("字符串字面量用双引号：" + "hello" + "，Java 14+ 还支持多行文本块 \"\"\"...\"\"\"（阶段 5 再讲）");
    }

    private static void demoConvert() {
        // 小范围 -> 大范围：自动提升，安全
        int intValue = 100;
        long autoLong = intValue;
        double autoDouble = intValue;
        System.out.println("int 100 自动提升为 long：" + autoLong + "，提升为 double：" + autoDouble);

        // 大范围 -> 小范围：必须强制转换，编译器要求你显式写出 (类型) 表示「我知道会丢数据」
        double price = 3.99;
        int cut = (int) price;      // 直接截断小数部分，不是四舍五入
        System.out.println("(int) 3.99 = " + cut + "；想四舍五入要用 Math.round： " + Math.round(price));

        // byte 只有 8 位，200 的二进制低 8 位按有符号解释就是 -56，这叫「溢出回绕」
        byte wrap = (byte) 200;
        System.out.println("(byte) 200 = " + wrap + "（超范围时按低位截断，不会抛异常）");

        // long 转 int：高 32 位被直接丢掉，结果完全不可预期
        long huge = 1L << 40;
        int truncated = (int) huge;
        System.out.println("(int) (1L << 40) = " + truncated + "（高位被截掉）");

        // 整数运算中的类型提升：byte 参与运算会先提升为 int，所以结果要再转回 byte
        byte x = 100;
        byte y = 100;
        byte sum = (byte) (x + y);  // 如果不强转，x + y 的类型是 int，赋给 byte 编译报错
        System.out.println("byte 100 + 100 实际是 int 200，强转回 byte = " + sum);

        // char 参与运算同样提升为 int，想得到字符必须转回来
        char next = (char) ('A' + 2);
        System.out.println("'A' + 2 再转 char = " + next);

        System.out.println("提醒：金额别用 double（0.1 + 0.2 != 0.3），阶段 3 会用 BigDecimal 解决");
    }

    private static void demoOverflow() {
        int max = Integer.MAX_VALUE;
        System.out.println("Integer.MAX_VALUE = " + max);
        // 溢出不会抛异常，会悄悄变成最小值，这类 bug 在生产中极难发现
        System.out.println("Integer.MAX_VALUE + 1 = " + (max + 1));
        System.out.println("Integer.MIN_VALUE = " + Integer.MIN_VALUE);

        // 需要「溢出就报错」时，用 JDK 自带的精确运算方法
        try {
            int unsafe = Math.addExact(max, 1);
            System.out.println("不会执行到这里：" + unsafe);
        } catch (ArithmeticException e) {
            System.out.println("Math.addExact 溢出会抛 ArithmeticException：" + e.getMessage());
        }

        // 计算前先提升为 long 是常见做法：先把结果类型放大，再截断才安全
        long safe = (long) max + 1;
        System.out.println("(long) max + 1 = " + safe);

        // 浮点数的经典精度问题：二进制无法精确表示 0.1
        double moneyPitfall = 0.1 + 0.2;
        System.out.println("0.1 + 0.2 = " + moneyPitfall + "，与 0.3 相等吗？" + (moneyPitfall == 0.3));
    }

    private static void demoVar() {
        // var 是 JDK 10 的「局部变量类型推断」：编译器根据右边推断类型，编译后和手写类型完全一样。
        // 它不是动态类型！类型一旦推断出来就不能改，所以 Java 不是「像 JS 一样弱类型」。
        var number = 10;            // int
        var longNumber = 10L;       // long
        var ratio = 0.5;            // double
        var text = "hello";         // String
        var flag = true;            // boolean
        var list = new java.util.ArrayList<String>(); // 右侧泛型可省略为 <>，左侧直接用 var 更省字

        System.out.println("var number 的真实类型：" + ((Object) number).getClass().getSimpleName());
        System.out.println("var longNumber 的真实类型：" + ((Object) longNumber).getClass().getSimpleName());
        System.out.println("var ratio 的真实类型：" + ((Object) ratio).getClass().getSimpleName());
        System.out.println("var text 的真实类型：" + text.getClass().getSimpleName());
        System.out.println("var flag 的真实类型：" + ((Object) flag).getClass().getSimpleName());
        System.out.println("var list 的真实类型：" + list.getClass().getSimpleName());

        // 限制（写出来会编译失败，这里只说明）：
        // 1. 不能用于字段、方法参数、方法返回值；
        // 2. 必须声明时初始化，var x; 编译报错；
        // 3. 不要为了省字写 var a = someMethod()，看不出类型反而害了后面读代码的人。
        // number = "字符串"; // 编译错误：int 不能装 String，var 推断出的类型是固定的
        System.out.println("var 只是省掉左边重复的类型名，本质仍是静态类型。");
    }

    private static void demoDefaultValue() {
        System.out.println("字段（成员变量）的默认值由 JVM 归零，可以直接读：");
        System.out.println("  byte=" + fieldByte + "，short=" + fieldShort + "，int=" + fieldInt + "，long=" + fieldLong);
        System.out.println("  float=" + fieldFloat + "，double=" + fieldDouble + "，char 码点=" + (int) fieldChar);
        System.out.println("  boolean=" + fieldBoolean + "，String=" + fieldString + "（引用类型默认 null）");

        // 局部变量完全不同：声明可以不给值，但「使用前必须赋值」，否则编译报
        // variable localValue might not have been initialized
        int localValue;
        localValue = 5;
        System.out.println("局部变量必须自己赋值才能用：localValue = " + localValue);

        // 与 JS 对比：JS 里 let x; 之后 x 是 undefined，可以随便打印；Java 直接把这种错误拦在编译期。
        // 这条规则看起来麻烦，实际上帮你消灭了 JS 里最常见的一类运行时 bug。
        System.out.println("结论：JS 把未初始化当 undefined 运行时才发现；Java 在编译期就报错。");
    }
}
