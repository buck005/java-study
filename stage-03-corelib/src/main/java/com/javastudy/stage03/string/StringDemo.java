package com.javastudy.stage03.string;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * 【本节目标】
 * 1. 弄清 String 为什么不可变，以及「不可变」带来的常量池复用。
 * 2. 搞清楚 == 与 equals 的区别：前者比引用地址，后者比内容。
 * 3. 明白循环里用 + 拼字符串的真实代价，以及 StringBuilder / StringBuffer 的分工。
 * 4. 看懂编码与乱码的因果关系（UTF-8 与 GBK 各占几个字节）。
 *
 * 【阅读顺序】
 * 先看 {@link #immutability()} 建立「String 是只读对象」的直觉，
 * 再看 {@link #constantPool()} 理解常量池和 intern，
 * 然后 {@link #equalsVsReference()} 区分 == 与 equals，
 * 接着 {@link #concatCost()}、{@link #builderVsBuffer()} 讲性能与选型，
 * 最后 {@link #charsetAndGarbled()} 讲编码。
 *
 * 【观察点】
 * - 每一处打印都标注了「得到的值 + 为什么」，重点看那些「看起来该变却没变」的地方。
 * - 对照 JavaScript：JS 的字符串同样不可变，但 JS 没有常量池、没有 == 与 equals 之分。
 */
public class StringDemo {

    public static void run() {
        immutability();
        constantPool();
        equalsVsReference();
        concatCost();
        commonApi();
        builderVsBuffer();
        charsetAndGarbled();
    }

    /**
     * 不可变性的原理：JDK 9 之后 String 内部是 `private final byte[] value`（JDK 8 是 char[]），
     * 加上类本身是 final，所有「修改」类方法都只能新建一个 String 返回。
     * 注意：final 修饰的是「引用不能指向别的数组」，但没有阻止数组元素被改，
     * 所以 JDK 用 private 把数组藏起来、不提供任何 setter，才真正做到了不可变。
     */
    private static void immutability() {
        System.out.println("---- 1. String 的不可变 ----");

        String origin = "hello";
        String upper = origin.toUpperCase();
        String concat = origin.concat(" world");

        // 三次打印会证明：对 origin 的任何「修改」都没有影响它本身
        System.out.println("origin        = " + origin);
        System.out.println("origin.toUpperCase() 的返回值 = " + upper + "（origin 仍是 " + origin + "）");
        System.out.println("origin.concat(\" world\") 的返回值 = " + concat + "（origin 仍是 " + origin + "）");

        // 每次「修改」都会产生新对象，所以引用比较必然不相等
        System.out.println("origin.toUpperCase() == origin ? " + (upper == origin));
        System.out.println("新对象的内存地址不同，这就是「每次操作都返回新对象」的直接证据");

        // 和 JavaScript 的对比：JS 里 s.toUpperCase() 同样不改 s，
        // 但 JS 的字符串是原始值（primitive），压根没有「对象地址」可比较，也就没有这套坑。
    }

    /**
     * 字符串常量池：字面量在编译期就进入 class 文件的常量表，类加载时驻留到堆中的字符串池。
     * 所以内容相同的字面量共用同一个对象；而 new String(...) 强制在堆里再造一个。
     * 编译器还会做「常量折叠」：纯粹由字面量参与的 + 运算会在编译期算完。
     */
    private static void constantPool() {
        System.out.println("\n---- 2. 常量池与 intern ----");

        String a = "abc";
        String b = "abc";
        System.out.println("a == b（两个相同的字面量）      : " + (a == b) + "  -> 都指向常量池里的同一个对象");

        String c = new String("abc");
        System.out.println("a == new String(\"abc\")        : " + (a == c) + "  -> new 强制在堆里新建对象");

        // 编译期常量折叠："ab" + "cd" 在编译后就是 "abcd"，运行期没有任何拼接动作
        String d = "ab" + "cd";
        String e = "abcd";
        System.out.println("\"ab\"+\"cd\" == \"abcd\"（编译期折叠）: " + (d == e));

        // 只要参与拼接的有一方是变量，折叠就失效，改在运行期用 StringBuilder 拼出新对象
        String half = "ab";
        String f = half + "cd";
        System.out.println("变量参与拼接 half+\"cd\" == \"abcd\": " + (f == e) + "  -> 运行期新对象，不在池里");

        // intern()：手动把堆上的字符串「登记」进常量池，返回池里那一个
        String g = new String("abc").intern();
        System.out.println("new String(\"abc\").intern() == a  : " + (g == a) + "  -> intern 返回池中对象");

        System.out.println("结论：判断内容一律用 equals；== 只适合判断「是不是同一个对象」");
    }

    /**
     * == 比较的是引用（是不是同一个对象），equals 被 String 重写成逐字符比较内容。
     * 前端同学最容易把 JS 的 === 直觉带过来：JS 里 === 对字符串就是比值，
     * 而 Java 的 == 对引用类型永远比地址。
     */
    private static void equalsVsReference() {
        System.out.println("\n---- 3. == 与 equals ----");

        String s1 = new String("java");
        String s2 = new String("java");

        System.out.println("s1 == s2        : " + (s1 == s2) + "  -> 两个不同对象");
        System.out.println("s1.equals(s2)   : " + s1.equals(s2) + "  -> 内容相同");
        // equalsIgnoreCase 用来避免大小写带来的误判；compareTo 用来排序
        System.out.println("s1.equalsIgnoreCase(\"JAVA\") : " + s1.equalsIgnoreCase("JAVA"));

        // 坑：equals 的参数可能为 null，调用方是 null 时会 NPE（此时应把常量写前面）
        String maybeNull = null;
        System.out.println("\"java\".equals(maybeNull) : " + "java".equals(maybeNull) + "  -> 常量在前，安全");
        try {
            // 这里故意演示反例：null 调用实例方法必然 NPE
            boolean ignored = maybeNull.equals("java");
            System.out.println("不会走到这里：" + ignored);
        } catch (NullPointerException ex) {
            System.out.println("maybeNull.equals(\"java\") 抛了 NullPointerException（变量在前，危险）");
        }
    }

    /**
     * 循环里用 + 拼接的代价：每次 + 都会新建 StringBuilder、append 完再 toString，
     * 也就是「n 次循环 ≈ n 个临时对象 + n 次全量拷贝」。
     * 这里不打印耗时（耗时随机器波动，不可复现），而是用算术把拷贝量算给你看。
     */
    private static void concatCost() {
        System.out.println("\n---- 4. 循环里用 + 拼字符串的代价 ----");

        int rounds = 10_000;
        String text = "";
        for (int i = 0; i < rounds; i++) {
            text = text + "x";
        }
        // 第 i 轮要把前 i-1 个字符整体拷进新对象，累计拷贝量约 n*(n+1)/2
        long copiedChars = (long) rounds * (rounds + 1) / 2;
        System.out.println("循环 " + rounds + " 次后结果长度 = " + text.length());
        System.out.println("累计被拷贝的字符数约 = " + copiedChars + "（平方级，n 越大越致命）");
        System.out.println("等价于：每次 + 都 new 一个 StringBuilder，append 后再 toString");

        // 正确写法：复用同一个 StringBuilder，只追加不拷贝
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < rounds; i++) {
            builder.append("x");
        }
        System.out.println("StringBuilder 版本结果长度 = " + builder.length() + "，扩容是倍增的，拷贝量是线性级");

        // 编译器只在「单条语句内的连续 +」上做优化：a + b + c 会合成一次 StringBuilder，
        // 但循环体内的 + 无法合并，因为每轮都要重新读 text 的值。
    }

    /** 常用 API 速览：只挑工作里出现频率最高的那些，并指出返回值是新对象。 */
    private static void commonApi() {
        System.out.println("\n---- 5. 常用 API ----");

        String s = "  Java-Study-2026  ";
        System.out.println("原始值            : [" + s + "]");
        System.out.println("trim()            : [" + s.trim() + "]          去两端空格（只认 <= U+0020）");
        System.out.println("strip()           : [" + s.strip() + "]          去两端空白（含全角空格，JDK 11+ 推荐）");
        System.out.println("length()          : " + s.length());
        System.out.println("charAt(2)         : " + s.charAt(2));
        System.out.println("substring(2, 6)   : [" + s.substring(2, 6) + "]       左闭右开，和 JS 的 slice 一样");
        System.out.println("indexOf(\"Study\")  : " + s.indexOf("Study"));
        System.out.println("contains(\"Java\")  : " + s.contains("Java"));
        System.out.println("startsWith(\"  J\") : " + s.startsWith("  J"));
        System.out.println("replace(\"-\", \"/\") : [" + s.replace("-", "/") + "]  返回新串，不改原串");
        System.out.println("toUpperCase()     : [" + s.toUpperCase() + "]");
        System.out.println("repeat(2)         : [" + "ab".repeat(2) + "]");
        System.out.println("isBlank()         : " + "   ".isBlank() + "       判空白串请用 isBlank，不是 isEmpty");
        System.out.println("isEmpty()         : " + "".isEmpty());

        // split 是正则表达式！点号、竖线这类元字符必须转义，这是最经典的坑
        String csv = "a,b,,c";
        String[] parts = csv.split(",");
        System.out.println("split(\",\") 结果 = " + Arrays.toString(parts) + "  注意中间的空串被保留");
        System.out.println("split(\",\", -1) = " + Arrays.toString("a,b,,".split(",", -1)) + "  传 -1 才会保留末尾空串");
        System.out.println("split(\"\\\\.\") 才是按点号切（必须转义），直接 split(\".\") 会得到空数组长度 "
                + "x.y.z".split(".").length);

        System.out.println("String.join      = " + String.join("-", "a", "b", "c"));
        System.out.println("String.format    = " + String.format("%s 今年 %d 岁，余额 %.2f", "张三", 28, 12.5));
        System.out.println("formatted        = " + "%s-%s".formatted("x", "y"));
    }

    /**
     * StringBuilder 非线程安全但快，StringBuffer 每个方法都加 synchronized 但慢。
     * 结论：方法内部的局部拼装一律 StringBuilder；只有确实被多线程共享时才考虑 StringBuffer
     * （实际上更常见的做法是每个线程各用各的 StringBuilder）。
     */
    private static void builderVsBuffer() {
        System.out.println("\n---- 6. String vs StringBuilder vs StringBuffer ----");

        StringBuilder sb = new StringBuilder("start");
        sb.append('-').append(1).append(true).insert(0, ">>").reverse().reverse();
        System.out.println("链式拼装结果 = " + sb);
        System.out.println("length = " + sb.length() + "，capacity = " + sb.capacity() + "（容量按倍增扩容，不保证等于 length）");

        StringBuffer buffer = new StringBuffer("buffer");
        buffer.append("-ok");
        System.out.println("StringBuffer 结果 = " + buffer + "（方法带 synchronized，单线程下更慢）");

        // 打印一张对照表比记忆更牢
        System.out.println("+-----------+---------+----------+----------------------------+");
        System.out.println("| 类型      | 可变    | 线程安全 | 适用场景                   |");
        System.out.println("+-----------+---------+----------+----------------------------+");
        System.out.println("| String    | 不可变  | 天然安全 | 少量拼接、常量、Map 的 key |");
        System.out.println("| StringBuilder | 可变 | 不安全  | 方法内大量拼接（首选）     |");
        System.out.println("| StringBuffer  | 可变 | 安全    | 需要跨线程共享同一缓冲     |");
        System.out.println("+-----------+---------+----------+----------------------------+");
    }

    /**
     * 乱码的本质：写入时用了编码 A 得到字节，读取时用编码 B 去解释，字节序列被切错位。
     * 中文在 UTF-8 里通常 3 字节，在 GBK 里 2 字节——长度不同，所以最容易看出问题。
     */
    private static void charsetAndGarbled() {
        System.out.println("\n---- 7. 编码与乱码 ----");

        String cn = "中文";
        Charset utf8 = StandardCharsets.UTF_8;
        Charset gbk = Charset.forName("GBK");

        byte[] utf8Bytes = cn.getBytes(utf8);
        byte[] gbkBytes = cn.getBytes(gbk);
        System.out.println("UTF-8 字节数 = " + utf8Bytes.length + "，内容 = " + toHex(utf8Bytes));
        System.out.println("GBK   字节数 = " + gbkBytes.length + "，内容 = " + toHex(gbkBytes));
        System.out.println("同一个词，两种编码的字节完全不同，长度也不同");

        // 按写入时的编码读回来，一定正确
        System.out.println("正确解码 new String(utf8Bytes, UTF-8) = " + new String(utf8Bytes, utf8));
        // 故意用错的编码解码，就得到乱码（具体字形随终端字体而异，但一定不是"中文"）
        String garbled = new String(utf8Bytes, gbk);
        System.out.println("错误解码 new String(utf8Bytes, GBK)  = " + garbled + "  <- 这就是乱码的产生过程");

        System.out.println("规避方法：");
        System.out.println("  1) 读写文件、网络传输时显式传 Charset，别依赖平台默认（不同系统默认编码不同）");
        System.out.println("  2) 编译时统一 -encoding UTF-8，pom 里已配 project.build.sourceEncoding");
        System.out.println("  3) 数据库、HTTP 头、前端页面三处编码保持一致（浏览器里等价于 meta charset）");
    }

    private static String toHex(byte[] bytes) {
        StringBuilder hex = new StringBuilder();
        for (byte b : bytes) {
            // & 0xFF 把 byte 提升为 0~255，否则负数会被格式化成 ffffff**
            hex.append(String.format("%02X ", b & 0xFF));
        }
        return hex.toString().trim();
    }
}
