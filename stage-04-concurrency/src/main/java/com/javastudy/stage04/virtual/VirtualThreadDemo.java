package com.javastudy.stage04.virtual;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 【本节目标】
 * 1. 会用 JDK 21 的 Thread.ofVirtual() 创建虚拟线程。
 * 2. 用数据说话：10 万个虚拟线程 vs 200 个平台线程，对比创建耗时与线程切换成本。
 * 3. 说清虚拟线程适合什么场景（大量阻塞 IO）、不适合什么场景（CPU 密集、长时间 synchronized 阻塞）。
 *
 * 【阅读顺序】
 * createSimple() -> compareScale() -> virtualThreadPerTaskExecutor() -> cautions()
 *
 * 【观察点】
 * - 10 万个虚拟线程各自 sleep(1ms) 的总耗时只有几百毫秒到 1 秒多，
 *   因为虚拟线程在 sleep 时会“卸载”载体线程，不会真的阻塞操作系统线程。
 * - 若换成平台线程，每个线程默认要占约 1MB 栈内存（-Xss），10 万个就是约 100GB，机器直接崩，
 *   所以平台线程版本只创建 200 个。
 * - 虚拟线程默认是 daemon，且 isVirtual() 返回 true。
 *
 * 与前端的心智差异：
 * JS 的单线程天生就是“IO 密集最优解”：只有一个线程，靠事件循环处理海量 pending 的回调。
 * Java 传统模型用“一请求一线程”，线程贵、并发上万就撑不住，所以过去要靠 Netty 的 Reactor 模式。
 * 虚拟线程的目标就是把 Java 拉回 JS 那种“代码写成同步阻塞，但底层不占线程”的写法：
 * 你照样写 Thread.sleep / JDBC 阻塞调用，JVM 在阻塞点自动让出载体线程。
 */
public final class VirtualThreadDemo {

    private VirtualThreadDemo() {
    }

    public static void run() {
        createSimple();
        compareScale();
        virtualThreadPerTaskExecutor();
        cautions();
    }

    // ------------------------------------------------------------------
    // 1. 最基本的创建方式
    // ------------------------------------------------------------------
    private static void createSimple() {
        System.out.println("-- 1. Thread.ofVirtual()：创建一条虚拟线程 --");
        Thread virtualThread = Thread.ofVirtual().name("v-simple").start(() -> System.out.println(
                "  [v-simple] 运行中，isVirtual = " + Thread.currentThread().isVirtual()
                        + "，isDaemon = " + Thread.currentThread().isDaemon()));
        joinQuietly(virtualThread, 2000);
        System.out.println("  入口也支持 Thread.ofPlatform().name(\"p-simple\").start(...)，用来对比创建平台线程。");
    }

    // ------------------------------------------------------------------
    // 2. 规模对比：10 万虚拟线程 vs 200 平台线程
    // ------------------------------------------------------------------
    private static void compareScale() {
        System.out.println("-- 2. 规模对比：10 万虚拟线程 vs 200 平台线程，每个任务 sleep(1ms) --");
        int virtualCount = 100_000;
        int platformCount = 200;

        System.gc(); // 只是让内存基线干净一点，System.gc() 并不能保证真的回收
        long usedBeforeVirtual = usedMemoryBytes();
        long virtualStart = System.nanoTime();
        CountDownLatch virtualLatch = new CountDownLatch(virtualCount);
        for (int i = 0; i < virtualCount; i++) {
            final int index = i;
            Thread.ofVirtual().name("v-" + index).start(() -> {
                sleepQuietly(1);
                virtualLatch.countDown();
            });
        }
        boolean virtualFinished = awaitQuietly(virtualLatch, 60);
        long virtualMillis = (System.nanoTime() - virtualStart) / 1_000_000;
        long usedAfterVirtual = usedMemoryBytes();
        System.out.println("  虚拟线程：" + virtualCount + " 个，全部完成 = " + virtualFinished
                + "，耗时 ≈ " + virtualMillis + "ms，堆内存增量 ≈ "
                + (usedAfterVirtual - usedBeforeVirtual) / (1024 * 1024) + "MB");

        long usedBeforePlatform = usedMemoryBytes();
        // 平台线程这边只敢用 200 条线程的池：真开 10 万条平台线程，进程会直接起不来
        AtomicInteger platformSequence = new AtomicInteger(1);
        ExecutorService platformPool = Executors.newFixedThreadPool(platformCount,
                runnable -> new Thread(runnable, "p-worker-" + platformSequence.getAndIncrement()));
        long platformStart = System.nanoTime();
        CountDownLatch platformLatch = new CountDownLatch(platformCount);
        for (int i = 0; i < platformCount; i++) {
            platformPool.execute(() -> {
                sleepQuietly(1);
                platformLatch.countDown();
            });
        }
        boolean platformFinished = awaitQuietly(platformLatch, 30);
        long platformMillis = (System.nanoTime() - platformStart) / 1_000_000;
        platformPool.shutdown();
        try {
            platformPool.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        long usedAfterPlatform = usedMemoryBytes();
        System.out.println("  平台线程池：200 条线程跑 " + platformCount + " 个任务，全部完成 = " + platformFinished
                + "，耗时 ≈ " + platformMillis + "ms，堆内存增量 ≈ "
                + (usedAfterPlatform - usedBeforePlatform) / (1024 * 1024) + "MB");

        System.out.println("  说明：平台线程的“栈”是堆外内存，不在堆增量里体现；按默认 -Xss 1MB 估算，");
        System.out.println("        10 万个平台线程需要约 100GB 栈空间，创建到几千个就会出现");
        System.out.println("        OutOfMemoryError: unable to create native thread。");
        System.out.println("  结论：虚拟线程把“线程对象”放到堆上（几百字节），阻塞时让出载体线程，");
        System.out.println("        所以能轻松开到十万、百万级，专门对付“大量阻塞等待”的场景。");
        System.out.println("  内存数字波动很大（GC 时机不同），只看数量级：虚拟线程是 KB 级，平台线程是 MB 级。");
    }

    // ------------------------------------------------------------------
    // 3. 每个任务一条虚拟线程的执行器
    // ------------------------------------------------------------------
    private static void virtualThreadPerTaskExecutor() {
        System.out.println("-- 3. Executors.newVirtualThreadPerTaskExecutor()：最推荐的用法 --");
        // ExecutorService 在 JDK 19+ 实现了 AutoCloseable：close() = shutdown + 等待结束
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 1; i <= 5; i++) {
                final int id = i;
                futures.add(executor.submit(() -> {
                    sleepQuietly(id * 10L);
                    System.out.println("  [task-" + id + "] 线程 = " + Thread.currentThread().getName()
                            + "，isVirtual = " + Thread.currentThread().isVirtual());
                    return id * id;
                }));
            }
            int total = 0;
            for (Future<Integer> future : futures) {
                try {
                    total += future.get(2, TimeUnit.SECONDS);
                } catch (Exception e) {
                    System.out.println("  取结果失败：" + e);
                }
            }
            System.out.println("  平方和 = " + total + "（1+4+9+16+25 = 55）");
        }
        System.out.println("  注意：虚拟线程执行器不为任务复用线程，每个任务一条，用完即弃，不需要池化。");
    }

    // ------------------------------------------------------------------
    // 4. 注意事项
    // ------------------------------------------------------------------
    private static void cautions() {
        System.out.println("-- 4. 虚拟线程的适用边界 --");
        System.out.println("  适合：HTTP 调用、数据库查询、消息队列等“大量线程在等待 IO”的场景（吞吐优先）。");
        System.out.println("  不适合 CPU 密集：算力就那么多，开十万条也只是排队，反而增加调度开销。");
        System.out.println("  小心 synchronized：JDK 21 里在 synchronized 块内阻塞会“钉住（pin）”载体线程，");
        System.out.println("                    载体线程被占满后其他虚拟线程无法调度；JDK 24 已改善这一点，");
        System.out.println("                    通用建议是虚拟线程里优先用 ReentrantLock 而不是 synchronized。");
        System.out.println("  小心 ThreadLocal：每条虚拟线程都有副本，十万条线程各自持有一份大对象，同样会撑爆内存。");
        System.out.println("  小心池化：不要用固定大小的池去“复用”虚拟线程，那是把虚拟线程当平台线程用，失去意义。");
        System.out.println("  调试：jstack 默认看不到虚拟线程，需要用 jcmd <pid> Thread.dump_to_file 导出。");
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------
    private static long usedMemoryBytes() {
        Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }

    private static void joinQuietly(Thread thread, long millis) {
        try {
            thread.join(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        if (thread.isAlive()) {
            System.out.println("  警告：线程 " + thread.getName() + " 在 " + millis + "ms 内没有结束");
        }
    }

    private static boolean awaitQuietly(CountDownLatch latch, long seconds) {
        try {
            return latch.await(seconds, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
