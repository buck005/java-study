package com.javastudy.stage04;

import com.javastudy.stage04.basic.ThreadBasicsDemo;
import com.javastudy.stage04.future.CompletableFutureDemo;
import com.javastudy.stage04.jvm.JvmBasicsDemo;
import com.javastudy.stage04.lock.ReentrantLockDemo;
import com.javastudy.stage04.pool.ThreadPoolDemo;
import com.javastudy.stage04.practice.Stage04Practice;
import com.javastudy.stage04.sync.DeadlockDemo;
import com.javastudy.stage04.sync.SynchronizedVolatileDemo;
import com.javastudy.stage04.tool.ConcurrentToolsDemo;
import com.javastudy.stage04.tool.ThreadLocalDemo;
import com.javastudy.stage04.virtual.VirtualThreadDemo;

/**
 * 【本节目标】
 * 阶段 4 的统一入口：按「线程基础 -> 线程安全 -> 死锁 -> 显式锁 -> 线程池 -> ThreadLocal
 * -> 并发工具 -> CompletableFuture -> 虚拟线程 -> JVM 基础 -> 练习」的顺序跑完所有示例。
 *
 * 【阅读顺序】
 * 不要一口气跑完就看下一阶段。建议每次只跑一个 Demo（把其它行注释掉），
 * 边看输出边读对应类的类头注释和方法内注释。
 *
 * 【观察点】
 * - 每一节之间输出 `===== 步骤 N：xxx =====`，方便对照 README 的「文件导读」。
 * - 整个入口大约耗时 10 ~ 15 秒（虚拟线程那一步最久），没有任何一步会卡住不返回。
 * - 每一步都自带超时或次数上限，这是并发示例的基本素养。
 *
 * 与前端的心智差异：
 * 这里没有“事件循环”也没有“微任务队列”，每一个 `new Thread().start()` 都真的多了一条执行流。
 * 如果你习惯性地把并发当成“异步回调的另一种写法”，一定会踩到可见性和原子性的坑。
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        System.out.println("===== 阶段 4：并发编程与 JVM 基础 =====");
        System.out.println("提示：本节是本路线最难的阶段，建议反复运行、对照注释观察输出。");

        section("步骤 1：线程基础（三种创建方式、生命周期、join、interrupt、sleep vs wait）");
        ThreadBasicsDemo.run();

        section("步骤 2：线程安全（原子性、可见性、volatile、对象锁与类锁）");
        SynchronizedVolatileDemo.run();

        section("步骤 3：死锁（复现 + 检测 + 三种修复思路）");
        DeadlockDemo.run();

        section("步骤 4：ReentrantLock 与 Condition（可中断锁、公平锁、有界队列）");
        ReentrantLockDemo.run();

        section("步骤 5：线程池（七大参数、拒绝策略、优雅关闭、参数估算）");
        ThreadPoolDemo.run();

        section("步骤 6：ThreadLocal（线程副本、脏数据、内存泄漏、InheritableThreadLocal）");
        ThreadLocalDemo.run();

        section("步骤 7：并发工具（CountDownLatch、CyclicBarrier、Semaphore、Atomic、并发容器）");
        ConcurrentToolsDemo.run();

        section("步骤 8：CompletableFuture（链式编排、异常处理、allOf/anyOf、超时）");
        CompletableFutureDemo.run();

        section("步骤 9：虚拟线程（JDK 21，10 万线程规模对比）");
        VirtualThreadDemo.run();

        section("步骤 10：JVM 基础（内存区域、栈溢出、类加载、GC 与排查命令）");
        JvmBasicsDemo.run();

        section("步骤 11：练习参考答案（5 个动手任务）");
        Stage04Practice.runAnswers();

        section("小结");
        System.out.println("1. 线程安全三要素：原子性（synchronized / 锁 / Atomic）、可见性（volatile / 锁）、有序性（happens-before）。");
        System.out.println("2. volatile 只解决可见性和禁止重排，不解决原子性；count++ 必须加锁或用 Atomic。");
        System.out.println("3. 死锁的根因是“等待环路”，解法是固定加锁顺序、减少锁粒度、tryLock 超时。");
        System.out.println("4. 线程池永远用 ThreadPoolExecutor 显式创建：有界队列 + 明确的拒绝策略 + 命名的 ThreadFactory。");
        System.out.println("5. ThreadLocal 用完必须 remove，尤其是在线程池里；原理是弱引用 key + 强引用 value。");
        System.out.println("6. CompletableFuture 的回调可能跑在任意线程，且必须自己传 Executor、自己加超时。");
        System.out.println("7. 虚拟线程解决“大量阻塞 IO 的线程成本”，不解决 CPU 密集，也不要把它们池化。");
        System.out.println("8. JVM 排查四件套：jps 找进程、jstack 看线程、jmap 看对象、jstat 看 GC。");
        System.out.println();
        System.out.println("下一步：进入 stage-05-modernjava，学习 Lambda、Stream、Optional、Record、sealed 与模式匹配——");
        System.out.println("        你会发现本阶段的函数式接口（Runnable / Callable / Supplier）正是 Lambda 的地基。");
    }

    private static void section(String title) {
        System.out.println();
        System.out.println("===== " + title + " =====");
    }
}
