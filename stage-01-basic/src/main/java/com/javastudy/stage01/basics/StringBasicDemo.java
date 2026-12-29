package com.javastudy.stage01.basics;

import java.util.Arrays;

/**
 * 【本节目标】
 * 1. 理解 String 的不可变性：所有「修改」方法其实都返回新对象，原对象永远不变。
 * 2. 搞清字符串常量池、== 与 equals 的区别、编译期拼接优化，从此不会再用 == 比较字符串。
 * 3. 会用 StringBuilder 做循环拼接，并用 nanoTime 亲手测出 String 拼接的性能差距。
 * 4. 熟练使用 substring / split / trim / strip / replace / isBlank 等高频 API。
 *
 * 【阅读顺序】
 * demoImmutable -> demoConstantPool -> demoCompileTimeConcat -> demoPerformance -> demoCommonApi。
 *
 * 【观察点】
 * - toUpperCase 之后原字符串没变、新对象地址不同。
 * - "java" == "java" 是 true，但 new String("java") == "java" 是 false。
 * - "ja" + "va" 与 "java" 是同一个池对象；变量参与的拼接就不是了。
 * - 循环拼接 String 与 StringBuilder 的耗时数量级差异。
 */
public class StringBasicDemo {

    public static void run() {
        demoImmutable();
        demoConstantPool();
        demoCompileTimeConcat();
        demoPerformance();
        demoCommonApi();
    }

    private static void demoImmutable() {
        String original = "hello";
        String upper = original.toUpperCase();

        // 两个对象地址不同，说明 toUpperCase 创建了新对象，而不是在原对象上改
        System.out.println("original = " + original + "，identityHashCode = " + System.identityHashCode(original));
        System.out.println("upper    = " + upper + "，identityHashCode = " + System.identityHashCode(upper));
        System.out.println("原字符串是否被改变？" + !original.equals("hello") + "（没有，这就是不可变）");

        // 为什么不可变：String 内部用 final 字段保存字节数组，且不对外暴露修改方法。
        // 好处：① 可以安全地共享（常量池、多线程传参不用拷贝）② 适合做 HashMap 的 key ③ 天然线程安全。
        // 代价：每次「修改」都要新建对象，循环里做 + 拼接会产生大量垃圾对象。

        // 看起来像「修改」的写法，其实是把新对象的引用重新赋给变量
        String text = "abc";
        text = text + "d"; // 等价于 text = new String(...)，旧对象 "abc" 变成垃圾
        System.out.println("text = " + text + "（变量换了指向，不是原对象被改）");
    }

    private static void demoConstantPool() {
        // 字符串字面量会进「字符串常量池」，相同的字面量复用同一个对象
        String a = "java";
        String b = "java";
        String c = new String("java"); // 显式 new：一定在堆上创建新对象
        String d = c.intern();         // intern：把内容放进池里，并返回池中的那个引用

        System.out.println("a == b -> " + (a == b) + "（同一个池对象）");
        System.out.println("a == c -> " + (a == c) + "（new 出来的是另一个对象）");
        System.out.println("a == d -> " + (a == d) + "（intern 之后指向池对象）");
        System.out.println("a.equals(c) -> " + a.equals(c) + "（比较内容，永远用这个）");
        System.out.println("结论：比较字符串内容一律用 equals，== 只在想判断「是不是同一个对象」时才用。");

        // 与 JS 对比：JS 的 === 对字符串比的是值，所以直觉上会以为 Java 的 == 也一样，这就是最大的坑。
        System.out.println("JS 里 'a' === 'a' 是 true（比值），Java 里 == 比的是引用地址，所以结果可能不同。");

        // 空字符串 vs null：'' 是长度为 0 的对象，null 表示压根没有对象
        String empty = "";
        String nullString = null;
        System.out.println("empty.length() = " + empty.length() + "，empty.isEmpty() = " + empty.isEmpty());
        System.out.println("nullString 不能调用任何方法，否则 NPE；判断顺序必须是 nullString == null || nullString.isEmpty()");
    }

    private static void demoCompileTimeConcat() {
        // 编译期常量折叠：两个都是字面量时，javac 直接把它们拼成 "java" 放进常量池
        String s1 = "ja" + "va";
        System.out.println("s1 == \"java\" -> " + (s1 == "java") + "（编译期已折叠成同一个常量）");

        // 变量参与的拼接发生在运行时，结果是堆上的新对象
        String prefix = "ja";
        String s2 = prefix + "va";
        System.out.println("s2 == \"java\" -> " + (s2 == "java") + "（运行时拼接，是新对象）");

        // final 修饰的局部变量属于「编译期常量」，又会触发折叠
        final String prefixFinal = "ja";
        String s3 = prefixFinal + "va";
        System.out.println("s3 == \"java\" -> " + (s3 == "java") + "（final 常量参与了折叠）");

        System.out.println("所以「编译期优化」的前提是：参与拼接的每一部分都是编译期常量。");
    }

    private static void demoPerformance() {
        int times = 20_000;

        // 写法一：每次循环都新建一个 String，并把旧内容复制一遍，复杂度 O(n^2)
        long start = System.nanoTime();
        String plusResult = "";
        for (int i = 0; i < times; i++) {
            plusResult += "a";
        }
        long plusCost = System.nanoTime() - start;

        // 写法二：StringBuilder 内部维护一个可扩容的字节数组，追加是均摊 O(1)
        long start2 = System.nanoTime();
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < times; i++) {
            builder.append("a");
        }
        String builderResult = builder.toString();
        long builderCost = System.nanoTime() - start2;

        System.out.println("循环 " + times + " 次拼接：");
        System.out.println("  String +=       耗时 " + plusCost / 1_000_000.0 + " ms，长度 " + plusResult.length());
        System.out.println("  StringBuilder   耗时 " + builderCost / 1_000_000.0 + " ms，长度 " + builderResult.length());
        System.out.println("  结果内容一致 = " + plusResult.equals(builderResult));
        String ratio = builderCost == 0 ? "无法计算" : String.valueOf(plusCost / builderCost);
        System.out.println("  String 的耗时约为 StringBuilder 的 " + ratio + " 倍（每次运行机器状态不同，看数量级即可）");

        // 结论：循环内拼接、或拼接次数不确定时，一律用 StringBuilder。
        // 单行拼几个字符串用 + 完全没问题，编译器会自动改用 StringBuilder（JDK 9+ 用 invokedynamic）。
        System.out.println("补充：StringBuffer 是 StringBuilder 的线程安全版，方法加了 synchronized，性能略低；单线程用 StringBuilder。");
    }

    private static void demoCommonApi() {
        String raw = "  Hello,Java World  ";
        System.out.println("原始字符串：[" + raw + "]");

        // trim 去掉首尾空白（只认 <= ' ' 的字符），strip 是 JDK 11 新增、按 Unicode 空白判断，更推荐
        System.out.println("trim()  -> [" + raw.trim() + "]");
        System.out.println("strip() -> [" + raw.strip() + "]（推荐，能处理全角空格等）");

        String text = raw.strip();
        System.out.println("length() = " + text.length());
        System.out.println("charAt(0) = " + text.charAt(0));
        System.out.println("indexOf(\"Java\") = " + text.indexOf("Java"));
        System.out.println("substring(6) = " + text.substring(6) + "（左闭右开区间，越界会抛异常）");
        System.out.println("substring(6, 10) = " + text.substring(6, 10));
        System.out.println("contains(\"World\") = " + text.contains("World"));
        System.out.println("startsWith(\"Hello\") = " + text.startsWith("Hello"));
        System.out.println("toUpperCase() = " + text.toUpperCase());
        System.out.println("replace('l', 'L') = " + text.replace('l', 'L') + "（返回新字符串）");
        System.out.println("replaceAll(\"o\", \"0\") = " + text.replaceAll("o", "0") + "（第一个参数是正则）");

        // split 的参数是正则表达式，这点和 JS 的 split 一样容易踩坑
        String csv = "a,b,,c";
        String[] parts = csv.split(",");
        System.out.println("split(\",\") 结果：" + Arrays.toString(parts) + "，长度 " + parts.length + "（空串会保留）");
        System.out.println("按数字切分：" + Arrays.toString("a1b22c".split("\\d+")));
        System.out.println("limit 参数控制切几段：" + Arrays.toString("a-b-c-d".split("-", 2)));
        System.out.println("空字符串 split 结果长度： " + "".split(",").length + "（是一个长度为 1 的数组，注意和 JS 不同）");

        // isBlank / isEmpty 的区别：前者判断「是否只有空白」，后者判断「长度是否为 0」
        System.out.println("\"   \".isBlank() = " + "   ".isBlank() + "，\"   \".isEmpty() = " + "   ".isEmpty());
        System.out.println("\"\".isBlank() = " + "".isBlank() + "，null 两者都不能调（会 NPE）");

        // 高频工具方法
        System.out.println("String.join(\"-\", ...) = " + String.join("-", "a", "b", "c"));
        System.out.println("\"ab\".repeat(3) = " + "ab".repeat(3));
        System.out.println("String.format(\"%s 今年 %d 岁\", \"张三\", 18) -> " + String.format("%s 今年 %d 岁", "张三", 18));
        System.out.println("String.valueOf(123) = " + String.valueOf(123) + "，Integer.parseInt(\"123\") = " + Integer.parseInt("123"));

        // toCharArray 与 new String(char[]) 是字符串与字符数组互转的标准做法
        char[] chars = "abc".toCharArray();
        System.out.println("toCharArray 后逐字符打印：" + Arrays.toString(chars) + "，还原：" + new String(chars));

        // 忽略大小写比较用 equalsIgnoreCase；排序比较用 compareTo（字典序，返回负数/0/正数）
        System.out.println("\"Java\".equalsIgnoreCase(\"JAVA\") = " + "Java".equalsIgnoreCase("JAVA"));
        System.out.println("\"apple\".compareTo(\"banana\") = " + "apple".compareTo("banana") + "（负数表示 apple 在前）");

        // 数字解析异常也要注意：parseInt 收到非数字会抛 NumberFormatException
        try {
            Integer.parseInt("12a");
        } catch (NumberFormatException e) {
            System.out.println("Integer.parseInt(\"12a\") 抛 NumberFormatException：" + e.getMessage());
        }
    }
}
