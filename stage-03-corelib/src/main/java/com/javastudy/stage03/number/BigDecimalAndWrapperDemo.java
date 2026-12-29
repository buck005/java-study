package com.javastudy.stage03.number;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 【本节目标】
 * 1. 分清基本类型与包装类，理解自动装箱 / 拆箱以及它带来的空指针风险。
 * 2. 记住 Integer 缓存区间（-128~127），避免用 == 比较包装类。
 * 3. 理解 double 的二进制表示误差，从而明白为什么金额必须用 BigDecimal。
 * 4. 掌握 BigDecimal 的正确用法：字符串构造、指定精度、指定舍入模式。
 *
 * 【阅读顺序】
 * 1. {@link #wrapperBoxing()}  包装类与装箱拆箱
 * 2. {@link #integerCache()}   Integer 缓存陷阱（本节最重要的坑）
 * 3. {@link #nullUnboxing()}   null 拆箱 NPE
 * 4. {@link #doubleError()}    double 的误差
 * 5. {@link #bigDecimalBasics()}   BigDecimal 构造与比较
 * 6. {@link #bigDecimalArithmetic()}  加减乘除、精度与舍入
 * 7. {@link #moneyExample()}   金额计算实战
 *
 * 【观察点】
 * - 所有「看起来相等却不等」的地方，答案都在注释里。
 * - JS 只有一种 number（IEEE 754 双精度），所以 JS 里 0.1+0.2 同样出问题；
 *   Java 除了 double 还有 BigDecimal 这个精确十进制类型，这是它比 JS 强的地方。
 */
public class BigDecimalAndWrapperDemo {

    public static void run() {
        wrapperBoxing();
        integerCache();
        nullUnboxing();
        doubleError();
        bigDecimalBasics();
        bigDecimalArithmetic();
        moneyExample();
    }

    /**
     * 8 种基本类型各有一个包装类（int→Integer、char→Character，其余只是首字母大写）。
     * 集合、泛型只能用包装类，所以「基本类型 ↔ 包装类」的转换极其频繁，
     * 编译器为此提供了自动装箱（valueOf）与自动拆箱（xxxValue）。
     */
    private static void wrapperBoxing() {
        System.out.println("---- 1. 包装类与自动装箱拆箱 ----");

        // 自动装箱：编译器把 127 改写成 Integer.valueOf(127)
        Integer boxed = 127;
        // 自动拆箱：编译器把 boxed 改写成 boxed.intValue()
        int primitive = boxed;

        System.out.println("boxed = " + boxed + "，primitive = " + primitive);
        System.out.println("Integer.MAX_VALUE = " + Integer.MAX_VALUE + "，Integer.MIN_VALUE = " + Integer.MIN_VALUE);

        // 包装类的价值：能表达 null、能进集合、有工具方法
        Integer nullable = null;
        System.out.println("包装类可以赋 null：" + nullable);
        System.out.println("parseInt(\"42\")  = " + Integer.parseInt("42") + "  -> 字符串转数字，前端等价于 parseInt");
        System.out.println("toBinaryString(10) = " + Integer.toBinaryString(10));
        System.out.println("Integer.compare(3, 5) = " + Integer.compare(3, 5) + "  -> 负数表示前者小，别用 a - b 防止溢出");

        // 基本类型默认值 0，包装类默认值 null —— 这是实体类（DTO）字段用包装类的原因：
        // 0 分不清「用户没填」和「用户填了 0」，null 可以。
        System.out.println("表单项没提交时，Integer 字段是 null，int 字段会被默认填 0，两者语义完全不同");
    }

    /**
     * Integer 缓存：Integer.valueOf(int) 对 -128~127 直接返回缓存数组里的现成对象。
     * 所以这个区间内 == 为 true，区间外 == 为 false —— 完全不可依赖的行为。
     * 注意：用 new Integer(...) 永远是新对象（JDK 9 起已标记废弃）。
     */
    private static void integerCache() {
        System.out.println("\n---- 2. Integer 缓存陷阱 ----");

        Integer a = 100;   // 等价于 Integer.valueOf(100) -> 命中缓存
        Integer b = 100;
        System.out.println("100 == 100（都走 valueOf）      : " + (a == b) + "  -> 缓存区间内，是同一个对象");

        Integer c = 1000;  // 超出缓存区间 -> 每次新建对象
        Integer d = 1000;
        System.out.println("1000 == 1000（都走 valueOf）    : " + (c == d) + "  -> 超出 -128~127，两个不同对象");

        // 一旦有一边是基本类型，== 会触发拆箱变成数值比较，结果又变成 true —— 更加迷惑
        int e = 1000;
        System.out.println("1000 == int 1000（拆箱后比数值）: " + (c == e) + "  -> 一边是 int 就比数值");

        // 正确姿势：永远用 equals 或先拆箱
        System.out.println("c.equals(d)                     : " + c.equals(d) + "  -> 包装类比较一律 equals");
        System.out.println("c.intValue() == d.intValue()    : " + (c.intValue() == d.intValue()));

        // 缓存上限可用系统属性调整，但业务代码不该依赖这一点
        System.out.println("缓存上限（默认 127）= " + Integer.getInteger("java.lang.Integer.IntegerCache.high", 127));
        System.out.println("Long 同样有 -128~127 的缓存；Double、Float 没有缓存，永远是新对象");

        // 顺带一个坑：Boolean 的 valueOf 也是缓存，但那是仅有的两个实例，用 == 恰好也安全。
        Boolean t1 = true;
        Boolean t2 = Boolean.valueOf("true");
        System.out.println("Boolean 的 valueOf 只有两个实例，t1 == t2 : " + (t1 == t2));
    }

    /** 拆箱是隐式的：编译器自动调用 intValue()，对象为 null 时直接 NPE，且报错行号常指向别处。 */
    private static void nullUnboxing() {
        System.out.println("\n---- 3. null 拆箱导致 NPE ----");

        Integer count = null;
        try {
            // 这一行会拆箱：null.intValue() -> NPE
            int total = count + 1;
            System.out.println("不会执行：" + total);
        } catch (NullPointerException ex) {
            // 注意 getMessage() 在 JDK 14+ 的 helpful NPE 里会给出具体变量名
            System.out.println("Integer 参与算术时被拆箱 -> NullPointerException");
            System.out.println("  异常信息：" + ex.getMessage());
        }

        // 提前兜底的两种写法
        int safeA = count == null ? 0 : count;
        int safeB = java.util.Objects.requireNonNullElse(count, 0);
        System.out.println("三元兜底 = " + safeA + "，Objects.requireNonNullElse = " + safeB);

        // 三元表达式还有一个隐藏坑：两个分支类型不同会发生意想不到的拆箱
        Integer x = null;
        try {
            // 因为另一个分支是 0（int），整个三元表达式被提升为 int，x 被拆箱 -> NPE
            Integer result = true ? x : 0;
            System.out.println("不会执行：" + result);
        } catch (NullPointerException ex) {
            System.out.println("三元表达式两侧类型不一致（Integer 与 int）也会触发拆箱 NPE");
        }
    }

    /**
     * double 用 64 位二进制浮点（IEEE 754）表示，0.1 这类十进制小数无法用有限二进制精确表示，
     * 加起来的误差会在比较时暴露。JS 的 number 也是同一套标准，所以你在浏览器里也见过
     * 0.1 + 0.2 = 0.30000000000000004。
     */
    private static void doubleError() {
        System.out.println("\n---- 4. double 的精度问题 ----");

        double sum = 0.1 + 0.2;
        System.out.println("0.1 + 0.2            = " + sum);
        System.out.println("sum == 0.3           ? " + (sum == 0.3) + "  -> 二进制无法精确表示 0.1/0.2/0.3");
        System.out.println("差值                 = " + (sum - 0.3));

        // 用 BigDecimal 的 valueOf(double) 才能看到 double 的真实值（很长的一串）
        System.out.println("BigDecimal.valueOf(0.1) = " + BigDecimal.valueOf(0.1));
        // new BigDecimal(0.1) 会把 double 的完整二进制值原样搬进来，比 valueOf 更长更脏
        System.out.println("new BigDecimal(0.1)     = " + new BigDecimal(0.1));

        // 累加误差会放大：1000 次 0.1 相加不再等于 100
        double acc = 0.0;
        for (int i = 0; i < 1000; i++) {
            acc += 0.1;
        }
        System.out.println("0.1 累加 1000 次     = " + acc + "，是否等于 100 ? " + (acc == 100.0));

        System.out.println("结论：需要精确十进制的场景（金额、税率、计量）一律 BigDecimal，double 只用于科学计算/图形");
    }

    /** 构造 BigDecimal 一定用 String 或 valueOf，并记住 equals 会连 scale 一起比。 */
    private static void bigDecimalBasics() {
        System.out.println("\n---- 5. BigDecimal 构造与比较 ----");

        BigDecimal fromString = new BigDecimal("0.1");
        BigDecimal fromDouble = BigDecimal.valueOf(0.1);
        BigDecimal fromBadDouble = new BigDecimal(0.1);
        System.out.println("new BigDecimal(\"0.1\")       = " + fromString);
        System.out.println("BigDecimal.valueOf(0.1)      = " + fromDouble + "  -> 内部先转成字符串，值等于 \"0.1\"");
        System.out.println("new BigDecimal(0.1)          = " + fromBadDouble + "  -> 把 double 的二进制误差全带进来了");

        System.out.println("new BigDecimal(\"0.1\") == new BigDecimal(0.1) ? "
                + fromString.equals(fromBadDouble));

        // equals 同时比较数值和 scale（小数位数），compareTo 只比数值
        BigDecimal one = new BigDecimal("1.0");
        BigDecimal anotherOne = new BigDecimal("1.00");
        System.out.println("1.0.equals(1.00)   = " + one.equals(anotherOne) + "  -> scale 不同，equals 为 false");
        System.out.println("1.0.compareTo(1.00)= " + one.compareTo(anotherOne) + "  -> compareTo 只看数值");

        // 整数运算同样推荐用字符串构造，避免 long 溢出
        System.out.println("new BigDecimal(\"0.1\").add(new BigDecimal(\"0.2\")) = "
                + new BigDecimal("0.1").add(new BigDecimal("0.2")) + "  -> 精确的 0.3");
    }

    /**
     * 加减乘直接算；除法必须给精度和舍入模式，否则遇到除不尽的场景会抛
     * ArithmeticException: Non-terminating decimal expansion。
     */
    private static void bigDecimalArithmetic() {
        System.out.println("\n---- 6. 加减乘除、精度与舍入 ----");

        BigDecimal a = new BigDecimal("10");
        BigDecimal b = new BigDecimal("3");
        System.out.println("10 + 3 = " + a.add(b));
        System.out.println("10 - 3 = " + a.subtract(b));
        System.out.println("10 * 3 = " + a.multiply(b));

        try {
            // 10/3 是无限循环小数，不指定精度必然抛异常
            System.out.println(a.divide(b));
        } catch (ArithmeticException ex) {
            System.out.println("divide 不带参数 -> ArithmeticException: " + ex.getMessage());
        }

        // 正确写法：给 scale（小数位）+ RoundingMode（舍入模式）
        System.out.println("10/3 保留 2 位 HALF_UP = " + a.divide(b, 2, RoundingMode.HALF_UP));

        // 不想要的位数用 setScale 截断/进位
        BigDecimal price = new BigDecimal("19.995");
        System.out.println("19.995 setScale(2, HALF_UP)   = " + price.setScale(2, RoundingMode.HALF_UP));
        System.out.println("19.995 setScale(2, DOWN)      = " + price.setScale(2, RoundingMode.DOWN) + "  -> 直接截断");
        System.out.println("19.994 setScale(2, HALF_UP)   = " + new BigDecimal("19.994").setScale(2, RoundingMode.HALF_UP));

        System.out.println("常用舍入模式：");
        System.out.println("  HALF_UP   四舍五入（财务最常用，负数远离 0）");
        System.out.println("  HALF_EVEN 银行家舍入（.5 时取偶数，减少累计偏差，统计/对账常用）");
        System.out.println("  DOWN      向 0 截断（相当于 Math.floor 的绝对值语义）");
        System.out.println("2.5 / 3.5 用 HALF_EVEN 分别是 "
                + new BigDecimal("2.5").setScale(0, RoundingMode.HALF_EVEN) + " 和 "
                + new BigDecimal("3.5").setScale(0, RoundingMode.HALF_EVEN));

        // 除以 0 也会抛 ArithmeticException，业务里要提前拦住
        try {
            a.divide(BigDecimal.ZERO, 2, RoundingMode.HALF_UP);
        } catch (ArithmeticException ex) {
            System.out.println("除以 0 -> ArithmeticException: " + ex.getMessage());
        }
    }

    /** 金额计算的完整示例：单价 * 数量 - 折扣，再按人数分摊，最后做统计。 */
    private static void moneyExample() {
        System.out.println("\n---- 7. 金额计算实战 ----");

        BigDecimal unitPrice = new BigDecimal("19.99");
        int quantity = 3;
        BigDecimal discount = new BigDecimal("0.15"); // 15% 折扣

        BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(quantity));
        BigDecimal payable = total.multiply(BigDecimal.ONE.subtract(discount))
                .setScale(2, RoundingMode.HALF_UP);
        System.out.println("单价 " + unitPrice + " x " + quantity + " = " + total);
        System.out.println("打 85 折后应付 = " + payable);

        // 分摊：100 元分给 3 个人，除不尽的部分必须显式处理，不能凭空消失
        BigDecimal amount = new BigDecimal("100.00");
        int people = 3;
        BigDecimal each = amount.divide(BigDecimal.valueOf(people), 2, RoundingMode.DOWN);
        BigDecimal last = amount.subtract(each.multiply(BigDecimal.valueOf(people - 1)));
        System.out.println(amount + " 分给 " + people + " 人：前 " + (people - 1) + " 人各 " + each + "，最后一人 " + last);
        System.out.println("校验：总和是否仍然等于原金额 ? "
                + (each.multiply(BigDecimal.valueOf(people - 1)).add(last).compareTo(amount) == 0));

        // 百分比换算：rate 用 0.06 而不是 6，避免业务里再除一次 100 引入误差
        BigDecimal rate = new BigDecimal("0.06");
        System.out.println("1000 元按 6% 计税 = " + new BigDecimal("1000").multiply(rate).setScale(2, RoundingMode.HALF_UP));

        System.out.println("牢记三条：构造用字符串、除法给精度与舍入、比较用 compareTo");
    }
}
