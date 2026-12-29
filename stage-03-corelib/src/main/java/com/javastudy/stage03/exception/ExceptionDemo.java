package com.javastudy.stage03.exception;

import java.io.IOException;

/**
 * 【本节目标】
 * 1. 记住异常体系：Throwable -> Error / Exception -> RuntimeException。
 * 2. 分清受检异常（编译期强制处理）与运行时异常（编译器不管）。
 * 3. 讲清 try-catch-finally 的执行顺序，并警惕「finally 里 return 吞异常」。
 * 4. 会用 try-with-resources 自动关闭资源，理解「抑制异常（suppressed）」。
 * 5. 会自定义业务异常、保留异常链、把底层异常包装成上层异常。
 * 6. 明白为什么生产代码不该 printStackTrace。
 *
 * 【阅读顺序】
 * 1. {@link #hierarchy()}           异常体系
 * 2. {@link #checkedException()}    受检异常
 * 3. {@link #runtimeException()}    运行时异常
 * 4. {@link #orderOfTryCatchFinally()}  执行顺序
 * 5. {@link #finallySwallow()}      finally 吞异常与覆盖返回值
 * 6. {@link #tryWithResources()}    自动关闭
 * 7. {@link #customAndChain()}      自定义异常与异常链
 * 8. {@link #wrapAndRethrow()}      包装后重抛
 * 9. {@link #whyNotPrintStackTrace()}  为什么不能用 printStackTrace
 *
 * 【观察点】
 * - 所有异常都在本文件里被捕获，程序不会中途退出（演示「吞异常」的那段是故意为之）。
 * - 对照 JS：JS 只有一个 Error 大类、没有受检异常、没有 finally 返回值覆盖问题，
 *   而 Java 用「受检异常」强迫你面对可恢复的错误。
 */
public class ExceptionDemo {

    public static void run() {
        hierarchy();
        checkedException();
        runtimeException();
        orderOfTryCatchFinally();
        finallySwallow();
        tryWithResources();
        customAndChain();
        wrapAndRethrow();
        whyNotPrintStackTrace();
    }

    /**
     * 异常体系（用注释画的类图）：
     *
     * <pre>
     * Throwable
     * ├── Error                     程序无法处理的严重问题，不要 catch
     * │   ├── OutOfMemoryError
     * │   └── StackOverflowError
     * └── Exception
     *     ├── 受检异常（checked）：编译器强制 try 或 throws
     *     │   ├── IOException
     *     │   │   └── FileNotFoundException
     *     │   ├── SQLException
     *     │   └── 自定义：extends Exception
     *     └── RuntimeException（非受检 unchecked）：编译器不管
     *         ├── NullPointerException
     *         ├── IllegalArgumentException
     *         ├── IndexOutOfBoundsException
     *         ├── ClassCastException
     *         ├── ArithmeticException
     *         └── 自定义：extends RuntimeException
     * </pre>
     */
    private static void hierarchy() {
        System.out.println("---- 1. 异常体系 ----");

        // 用 instanceof 直观验证继承关系
        Throwable npe = new NullPointerException("空指针");
        System.out.println("NullPointerException 是 Exception 吗 ? " + (npe instanceof Exception));
        System.out.println("是 RuntimeException 吗 ? " + (npe instanceof RuntimeException));
        System.out.println("IOException 是 RuntimeException 吗 ? " + (new IOException() instanceof RuntimeException)
                + "  -> 不是，所以它是受检异常");

        // 所有异常都能拿到 message、cause、以及（代价很高的）堆栈
        System.out.println("getMessage() = " + npe.getMessage());
        System.out.println("toString()   = " + npe);
        System.out.println("getCause()   = " + npe.getCause() + "  -> 没有 cause 时为 null");

        System.out.println("Error 不要捕获：它是 JVM 级别的故障（如 OOM），catch 住也恢复不了，反而掩盖问题");
    }

    /**
     * 受检异常：编译器强制你必须处理（try-catch）或者声明（throws）。
     * 设计意图：IO、数据库、网络这类失败是「预期之内且可恢复」的，逼调用方做决定。
     */
    private static void checkedException() {
        System.out.println("\n---- 2. 受检异常 ----");

        // 方式一：自己 catch 掉，转成默认值或业务异常
        try {
            String content = readConfig("/not/exist/config.properties");
            System.out.println("读取成功：" + content);
        } catch (IOException ex) {
            System.out.println("catch 到 IOException：" + ex.getMessage());
        }

        // 方式二：声明 throws，把责任交给上层（本例里 main 链路最终必须有人处理）
        try {
            System.out.println("caller 调用 throws 方法：" + callReadWithThrows());
        } catch (IOException ex) {
            System.out.println("上层收到 IOException：" + ex.getMessage());
        }

        // 注意：不加 try 也不写 throws 是编译错误，这一点和 JS 完全不同
        System.out.println("对照 JS：JS 里任何函数都可能抛错，但没有任何编译期检查，只能靠自觉写 try-catch");
    }

    /** 声明了 IOException，调用方必须处理。 */
    private static String readConfig(String path) throws IOException {
        // 示例不真的读文件，直接抛出以演示「受检异常必须被处理」
        throw new IOException("文件不存在: " + path);
    }

    private static String callReadWithThrows() throws IOException {
        return readConfig("/etc/app.properties");
    }

    /** 运行时异常：通常是「代码写错了」，不该靠 catch 兜底，而该修代码。 */
    private static void runtimeException() {
        System.out.println("\n---- 3. 运行时异常 ----");

        // 1) 空指针：调用 null 的方法
        String text = null;
        try {
            text.length();
        } catch (NullPointerException ex) {
            System.out.println("NullPointerException：" + ex.getMessage());
        }

        // 2) 数组越界
        int[] numbers = {1, 2, 3};
        try {
            System.out.println(numbers[5]);
        } catch (IndexOutOfBoundsException ex) {
            System.out.println("IndexOutOfBoundsException：" + ex.getMessage());
        }

        // 3) 类型转换
        Object value = "abc";
        try {
            Integer number = (Integer) value;
            System.out.println(number);
        } catch (ClassCastException ex) {
            System.out.println("ClassCastException：" + ex.getMessage());
        }

        // 4) 参数非法：主动抛出，比返回 null 更能让 bug 尽早暴露
        try {
            transferMoney(-100);
        } catch (IllegalArgumentException ex) {
            System.out.println("IllegalArgumentException：" + ex.getMessage());
        }

        // 5) 算术异常：整数除以 0
        try {
            int zero = 0;
            System.out.println(10 / zero);
        } catch (ArithmeticException ex) {
            System.out.println("ArithmeticException：" + ex.getMessage() + "（浮点除以 0 则是 Infinity，不抛异常）");
        }

        System.out.println("处理原则：运行时异常说明「调用方式不对」，应该在入口做参数校验，而不是到处 catch");
    }

    /** 执行顺序：try -> catch（匹配才进）-> finally（永远执行）-> 方法返回。 */
    private static void orderOfTryCatchFinally() {
        System.out.println("\n---- 4. try-catch-finally 执行顺序 ----");

        try {
            System.out.println("  [1] try 开始执行");
            throw new IllegalArgumentException("故意抛出");
        } catch (IllegalArgumentException ex) {
            System.out.println("  [2] catch 捕获到：" + ex.getMessage());
        } finally {
            System.out.println("  [3] finally 执行（无论是否抛异常、是否 return）");
        }

        // 多个 catch 从上到下匹配，所以「子类异常必须写在父类前面」
        try {
            throw new java.io.FileNotFoundException("文件缺失");
        } catch (java.io.FileNotFoundException ex) {
            System.out.println("  [4] 先匹配更具体的 FileNotFoundException");
        } catch (IOException ex) {
            System.out.println("  [5] 不会走到这里（上面已经匹配）");
        }

        // 如果 catch 顺序反过来，编译器直接报错：父类异常已捕获子类
        System.out.println("  把 catch (IOException) 写在 catch (FileNotFoundException) 前面 -> 编译错误");

        // JDK 7+ 多异常合并捕获，用 | 分隔（变量隐式 final）
        try {
            throw new java.sql.SQLException("SQL 出错");
        } catch (java.sql.SQLException | NumberFormatException ex) {
            System.out.println("  多异常合并捕获：" + ex.getClass().getSimpleName() + " - " + ex.getMessage());
        }

        System.out.println(" 注意：不要 catch (Exception) 一把抓，会把「编程错误」也一起吞掉");
    }

    /**
     * finally 的两个经典坑：
     * 1) finally 里 return，会把 try 里正在抛出的异常直接吞掉；
     * 2) finally 里改局部变量，不会影响已经算好的返回值（基本类型）。
     */
    private static void finallySwallow() {
        System.out.println("\n---- 5. finally 里 return 的危害 ----");

        int result = swallowException();
        System.out.println("吞异常的方法返回 = " + result + "  -> 异常消失了，调用方以为一切正常");

        int preserved = returnValueSnapshot();
        System.out.println("returnValueSnapshot() = " + preserved + "  -> try 里的 return 已经把 1 存好，finally 改不动它");

        // 正确写法：finally 只做清理，不做 return / 抛异常
        try {
            System.out.println("正确写法：finally 只负责释放资源");
        } finally {
            System.out.println("  finally 里没有 return，异常能正常向上传播");
        }

        System.out.println("记忆点：finally 里出现 return / throw，等于「用清理代码改写业务结果」，是 bug 温床");
    }

    private static int swallowException() {
        try {
            throw new IllegalStateException("这个异常会被 finally 的 return 吞掉");
        } finally {
            // 这一行让异常彻底消失，编译器和 IDE 都不会报错，但线上排障会极其痛苦
            return -1;
        }
    }

    private static int returnValueSnapshot() {
        int value = 1;
        try {
            return value;      // 返回值先被复制到操作数栈
        } finally {
            value = 2;         // 改的是局部变量，栈上的返回值仍是 1
            System.out.println("  finally 里把 value 改成了 " + value);
        }
    }

    /**
     * try-with-resources：自动调用 close()，且保证「后进先出」；
     * 如果 try 体里也抛异常，close 抛的异常会作为 suppressed 挂到主异常上，不会覆盖主异常。
     */
    private static void tryWithResources() {
        System.out.println("\n---- 6. try-with-resources ----");

        // 正常关闭
        try (DemoResource resource = new DemoResource("资源A")) {
            resource.use();
        }

        // 两个资源：关闭顺序与声明顺序相反
        try (DemoResource first = new DemoResource("资源1");
             DemoResource second = new DemoResource("资源2")) {
            first.use();
            second.use();
        }
        System.out.println("上面两行 close 的顺序是 资源2 -> 资源1（后开先关）");

        // 主异常 + 关闭时异常 -> 关闭异常变成 suppressed
        try (FailingResource resource = new FailingResource("会抛异常的资源")) {
            resource.use();
        } catch (IOException ex) {
            System.out.println("主异常：" + ex.getMessage());
            for (Throwable suppressed : ex.getSuppressed()) {
                System.out.println("  被抑制的异常（close 时抛出）：" + suppressed.getMessage());
            }
        }

        System.out.println("对照 JS：JS 没有这个语法，通常靠 try/finally 手动调用 close，忘了就泄漏");
    }

    /** 自定义业务异常：继承 RuntimeException 还是 Exception，决定了调用方要不要处理。 */
    private static void customAndChain() {
        System.out.println("\n---- 7. 自定义异常与异常链 ----");

        OrderService service = new OrderService();

        try {
            service.pay(150, 100);
            System.out.println("支付成功");
        } catch (InsufficientBalanceException ex) {
            // 业务异常携带结构化信息，比一个字符串 message 有用得多
            System.out.println("业务异常：" + ex.getMessage()
                    + "，需要 " + ex.getRequired() + "，只有 " + ex.getAvailable()
                    + "，错误码 = " + ex.getCode());
        }

        // 异常链：把底层原因作为 cause 传进去，排障时能一层层回溯
        try {
            service.loadProfile("u-1");
        } catch (ConfigLoadException ex) {
            System.out.println("上层异常：" + ex.getMessage());
            System.out.println("  getCause() = " + ex.getCause());
            System.out.println("  cause.getMessage() = " + ex.getCause().getMessage());
            System.out.println("  堆栈里的 Caused by 就是这么来的");
        }

        System.out.println("约定：业务异常放在统一位置（如 common 包），错误码集中管理，别各写各的");
    }

    /** 包装后重抛：底层细节不暴露给上层，但 cause 必须保留，否则排查时线索就断了。 */
    private static void wrapAndRethrow() {
        System.out.println("\n---- 8. 捕获后包装再抛出 ----");

        try {
            loadUserConfig("user-42");
        } catch (ConfigLoadException ex) {
            System.out.println("上层看到的是：" + ex.getMessage());
            System.out.println("底层原因仍然保留：" + ex.getCause().getMessage());
        }

        // 反例：丢掉 cause，只拼一句 message，堆栈从此断链
        try {
            loadUserConfig("user-43");
        } catch (ConfigLoadException ex) {
            System.out.println("如果写成 throw new RuntimeException(ex.getMessage())，就丢掉了 cause");
        }

        System.out.println("两种都行：throw new XxxException(\"描述\", cause) 或 e.addSuppressed(other)，关键是别丢 cause");
    }

    private static void loadUserConfig(String userId) throws ConfigLoadException {
        try {
            throw new IOException("磁盘 IO 失败");
        } catch (IOException ex) {
            // 包装：换成本模块的异常类型，同时把原始异常当作 cause 带上去
            throw new ConfigLoadException("加载用户配置失败: " + userId, ex);
        }
    }

    /** 参数校验：主动抛运行时异常，让「非法调用」在入口就暴露，而不是等下游出错。 */
    private static void transferMoney(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("转账金额必须大于 0，当前值 = " + amount);
        }
    }

    /**
     * printStackTrace 的问题：
     * 1) 输出到 stderr，绕过了日志框架（没有级别、没有 traceId、没有落盘与切割）；
     * 2) 生产环境 stderr 常被丢弃或混进别的输出，出事后无从查证；
     * 3) 大量调用时字符串拼接 + 堆栈抓取本身有性能开销。
     * 正确做法：用 SLF4J 之类的日志框架，logger.error("加载配置失败, userId={}", userId, ex)。
     */
    private static void whyNotPrintStackTrace() {
        System.out.println("\n---- 9. 为什么不该用 printStackTrace ----");

        try {
            throw new IllegalStateException("演示用异常");
        } catch (IllegalStateException ex) {
            // 这里只是演示「记录哪些信息」，真实项目应当交给日志框架
            String logLine = String.format("[ERROR] %s: %s（如需堆栈，由日志框架输出）",
                    ex.getClass().getName(), ex.getMessage());
            System.out.println("模拟日志输出 -> " + logLine);
        }

        System.out.println("三个要点：日志要带上下文（哪个用户、哪个参数）、要能分级、要能被收集系统检索");
        System.out.println("阶段 7 会统一用 SLF4J + Logback 替换所有 System.out 与 printStackTrace");
    }

    // ---------------- 下面是演示用的资源类型与业务类 ----------------

    /** 实现了 AutoCloseable 就能进 try-with-resources。 */
    static class DemoResource implements AutoCloseable {
        private final String name;

        DemoResource(String name) {
            this.name = name;
            System.out.println("  打开 " + name);
        }

        void use() {
            System.out.println("  使用 " + name);
        }

        @Override
        public void close() {
            System.out.println("  关闭 " + name);
        }
    }

    /** close 也会抛异常的资源，用来演示 suppressed。 */
    static class FailingResource implements AutoCloseable {
        private final String name;

        FailingResource(String name) {
            this.name = name;
        }

        void use() {
            System.out.println("  使用 " + name + "（准备抛异常）");
        }

        @Override
        public void close() throws IOException {
            throw new IOException("关闭 " + name + " 时失败");
        }
    }

    /** 自定义受检异常：调用方必须处理，适用于「业务上可恢复」的错误。 */
    static class InsufficientBalanceException extends Exception {
        private final String code;
        private final long required;
        private final long available;

        InsufficientBalanceException(String code, long required, long available) {
            super("余额不足");
            this.code = code;
            this.required = required;
            this.available = available;
        }

        String getCode() {
            return code;
        }

        long getRequired() {
            return required;
        }

        long getAvailable() {
            return available;
        }
    }

    /** 自定义运行时异常：用于「调用方无法恢复」的场景，不必在签名里声明。 */
    static class ConfigLoadException extends RuntimeException {
        ConfigLoadException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** 模拟业务服务：演示自定义异常怎么抛、怎么带信息。 */
    static class OrderService {

        void pay(long amount, long balance) throws InsufficientBalanceException {
            if (amount > balance) {
                throw new InsufficientBalanceException("E_BALANCE_NOT_ENOUGH", amount, balance);
            }
        }

        void loadProfile(String userId) {
            try {
                throw new IOException("数据库连接超时");
            } catch (IOException ex) {
                throw new ConfigLoadException("加载用户资料失败: " + userId, ex);
            }
        }
    }
}
