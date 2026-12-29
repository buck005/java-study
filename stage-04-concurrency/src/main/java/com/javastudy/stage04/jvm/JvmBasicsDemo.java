package com.javastudy.stage04.jvm;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.util.ArrayList;
import java.util.List;

/**
 * 【本节目标】
 * 1. 会用 Runtime / MemoryMXBean 读出当前 JVM 的堆内存与处理器数，理解 -Xmx、-Xss 的含义。
 * 2. 亲手触发一次 StackOverflowError 并捕获，理解“栈是每个线程私有的”。
 * 3. 说清类加载器层级与双亲委派（AppClassLoader -> PlatformClassLoader -> Bootstrap）。
 * 4. 建立 GC 与排查工具的索引：什么时候用 jps / jstack / jmap / jstat / arthas。
 *
 * 【阅读顺序】
 * runtimeInfo() -> stackOverflow() -> heapOomExplanation() -> classLoaderChain() -> gcAndTools()
 *
 * 【观察点】
 * - StackOverflowError 能被 catch 住，但捕获后不要再递归，且实际业务里几乎不应该 catch Error。
 * - 本 Demo 故意不真的制造堆 OOM：那样会把你的 IDE / 终端一次搞崩，
 *   只打印参数含义和对应的启动参数示例。
 * - String.class.getClassLoader() 是 null，因为核心类由 Bootstrap ClassLoader 加载。
 *
 * 与前端的心智差异：
 * 前端关心的是“V8 堆内存上限（约 2GB）与内存泄漏（闭包持有的 DOM 引用）”；
 * Java 关心的是“堆 / 元空间 / 线程栈 / 直接内存”四块怎么分，以及 GC 用哪个收集器。
 * 排查手段也完全不同：前端靠 Performance / Memory 面板，Java 靠命令行工具 jstack / jmap / jstat。
 */
public final class JvmBasicsDemo {

    /** 递归深度计数，用于在栈溢出后打印“跑到了多深”。 */
    private static int depth;

    private JvmBasicsDemo() {
    }

    public static void run() {
        runtimeInfo();
        stackOverflow();
        heapOomExplanation();
        classLoaderChain();
        gcAndTools();
    }

    // ------------------------------------------------------------------
    // 1. 运行时内存概览
    // ------------------------------------------------------------------
    private static void runtimeInfo() {
        System.out.println("-- 1. Runtime 内存信息 --");
        Runtime runtime = Runtime.getRuntime();
        long mb = 1024L * 1024L;
        System.out.println("  availableProcessors = " + runtime.availableProcessors() + "（决定 CPU 密集型线程池的大小）");
        System.out.println("  java.version        = " + System.getProperty("java.version"));
        System.out.println("  maxMemory    = " + runtime.maxMemory() / mb + " MB（对应 -Xmx，堆的上限）");
        System.out.println("  totalMemory  = " + runtime.totalMemory() / mb + " MB（已向操作系统申请到的堆）");
        System.out.println("  freeMemory   = " + runtime.freeMemory() / mb + " MB（堆内当前空闲）");
        System.out.println("  已用 ≈ " + (runtime.totalMemory() - runtime.freeMemory()) / mb + " MB");

        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heap = memoryBean.getHeapMemoryUsage();
        MemoryUsage nonHeap = memoryBean.getNonHeapMemoryUsage();
        System.out.println("  堆：init=" + heap.getInit() / mb + "MB used=" + heap.getUsed() / mb
                + "MB committed=" + heap.getCommitted() / mb + "MB max=" + heap.getMax() / mb + "MB");
        System.out.println("  非堆（元空间等）：used=" + nonHeap.getUsed() / mb
                + "MB committed=" + nonHeap.getCommitted() / mb + "MB");
        System.out.println("  JVM 内存区域：堆（对象）、元空间（类元数据，取代 JDK 8 前的永久代）、");
        System.out.println("                虚拟机栈（每个线程私有，放栈帧/局部变量）、本地方法栈、程序计数器。");
    }

    // ------------------------------------------------------------------
    // 2. 栈溢出
    // ------------------------------------------------------------------
    private static void stackOverflow() {
        System.out.println("-- 2. StackOverflowError：递归太深，栈帧把线程栈撑爆 --");
        depth = 0;
        try {
            recurse();
        } catch (StackOverflowError error) {
            System.out.println("  捕获到 StackOverflowError，递归深度 ≈ " + depth + "（不同机器/-Xss 配置不同）");
            System.out.println("  原因：每层递归都要压入一个栈帧，栈大小由 -Xss 决定（默认约 1MB）");
            System.out.println("  注意：Error 不是“业务异常”，线上不要 try-catch 它来继续跑，应修掉无限递归；");
            System.out.println("        另外捕获后栈已经接近用尽，尽量只做简单打印再退出。");
        }
        depth = 0;
    }

    private static void recurse() {
        depth++;
        long[] padding = new long[8]; // 让栈帧更大一点，溢出更快、演示更稳定
        if (padding.length == -1) {
            return; // 永远不成立，只是防止 JIT 把局部变量优化掉
        }
        recurse();
    }

    // ------------------------------------------------------------------
    // 3. 堆 OOM：只说清楚，不真的制造
    // ------------------------------------------------------------------
    private static void heapOomExplanation() {
        System.out.println("-- 3. 堆 OOM：演示参数与定位思路（不真的分配大内存）--");
        System.out.println("  故意不制造 OOM 的原因：一旦真的 OutOfMemoryError，JVM 可能长时间 Full GC 卡住，");
        System.out.println("  你正在跑的 IDE / 终端会一起卡死，学习体验极差。");
        System.out.println("  想自己试的话，单独开一个进程执行：");
        System.out.println("    java -Xmx64m -cp out com.javastudy.stage04.jvm.JvmBasicsDemo  # 配合一个不断往 List 里加对象的循环");
        System.out.println("  常见 OOM 类型：");
        System.out.println("    java.lang.OutOfMemoryError: Java heap space        -> 对象太多/太大，看 jmap -histo 找大头");
        System.out.println("    java.lang.OutOfMemoryError: Metaspace              -> 动态生成类太多（CGLIB/反射/热部署）");
        System.out.println("    java.lang.OutOfMemoryError: unable to create native thread -> 线程数超限，检查线程池/虚拟线程误用");
        System.out.println("    java.lang.OutOfMemoryError: Direct buffer memory    -> NIO 直接内存泄漏");
        System.out.println("  参数模板：-Xms 与 -Xmx 设成一样（避免堆反复扩缩）；-Xss 控制单线程栈；");
        System.out.println("            -XX:MaxMetaspaceSize 限制元空间；-XX:+HeapDumpOnOutOfMemoryError 让 OOM 时自动 dump。");

        List<String> keepAlive = new ArrayList<>();
        keepAlive.add("这里只创建一个很小的集合，用来演示“对象都挂在 GC Root 可达的地方，就不会被回收”。");
        System.out.println("  当前演示集合大小 = " + keepAlive.size() + "（保持引用，GC 不会回收它）");
    }

    // ------------------------------------------------------------------
    // 4. 类加载器层级与双亲委派
    // ------------------------------------------------------------------
    private static void classLoaderChain() {
        System.out.println("-- 4. 类加载器层级 --");
        ClassLoader appLoader = JvmBasicsDemo.class.getClassLoader();
        ClassLoader platformLoader = appLoader == null ? null : appLoader.getParent();
        ClassLoader bootstrapLoader = platformLoader == null ? null : platformLoader.getParent();
        System.out.println("  App ClassLoader（应用类加载器，加载 classpath 上的类）= " + appLoader);
        System.out.println("  Platform ClassLoader（平台类加载器，JDK 模块）= " + platformLoader);
        System.out.println("  Bootstrap ClassLoader（启动类加载器，C++ 实现）= " + bootstrapLoader + "（用 null 表示）");
        System.out.println("  String.class.getClassLoader() = " + String.class.getClassLoader() + "（null，说明由 Bootstrap 加载）");

        System.out.println("  双亲委派：收到加载请求先交给父加载器，父加载器加载不到才自己加载。");
        System.out.println("  好处 1：同一个类不会被不同加载器重复加载，保证类的唯一性（instanceof 才有意义）。");
        System.out.println("  好处 2：防止用户自定义 java.lang.String 覆盖核心类（安全）。");
        System.out.println("  打破双亲委派的场景：Tomcat 的 WebAppClassLoader（应用间隔离、热部署）、");
        System.out.println("                      JDBC SPI（用线程上下文类加载器反向委派）、OSGi。");
    }

    // ------------------------------------------------------------------
    // 5. GC 概念与排查命令
    // ------------------------------------------------------------------
    private static void gcAndTools() {
        System.out.println("-- 5. GC 概念与常用排查命令 --");
        System.out.println("  GC 怎么判断对象已死：可达性分析——从 GC Roots（栈上局部变量、静态变量、常量、JNI 引用）出发，");
        System.out.println("                      走不到的才算垃圾（不是引用计数，所以循环引用不会导致无法回收）。");
        System.out.println("  分代：新生代（Eden + Survivor，Minor GC 频繁且快）与老年代（对象存活久了晋升过去，Full GC 慢）。");
        System.out.println("  常见收集器：Serial（单线程，客户端）、Parallel（吞吐优先，JDK 8 默认）、");
        System.out.println("              CMS（低停顿，已废弃）、G1（JDK 9+ 默认，可预测停顿）、ZGC / Shenandoah（超低停顿，TB 级堆）。");
        System.out.println("  常用排查命令（按使用频次排序）：");
        System.out.println("    jps -l                         列出 Java 进程与主类");
        System.out.println("    jstack <pid>                   打印线程栈：定位死锁、线程阻塞、CPU 飙高在跑什么");
        System.out.println("    jmap -histo <pid> | head -20   看对象数量排行；jmap -dump:format=b,file=heap.hprof <pid> 导出堆");
        System.out.println("    jstat -gcutil <pid> 1000       每秒打印各代使用率与 GC 次数/耗时");
        System.out.println("    jcmd <pid> VM.flags            查看实际生效的 JVM 参数");
        System.out.println("    arthas（阿里）                 线上诊断神器：dashboard / thread / heapdump / trace / watch");
        System.out.println("  定位套路：CPU 飙高 -> top -Hp <pid> 找线程 id -> 转 16 进制 -> jstack 里搜 nid；");
        System.out.println("            内存涨 -> jstat 看老年代是否持续上涨 -> jmap dump -> MAT / JProfiler 分析支配树。");
    }
}
