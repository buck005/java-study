package com.javastudy.stage04.pool;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 【本节目标】
 * 1. 记住 ThreadPoolExecutor 七大参数的含义，并能解释“任务提交后到底去了哪里”。
 * 2. 亲手触发一次拒绝策略（AbortPolicy 抛 RejectedExecutionException）。
 * 3. 会用自定义 ThreadFactory 给线程起名（线上排查的刚需）。
 * 4. 会用 submit(Callable) 拿返回值，会用 shutdown + awaitTermination 优雅关闭。
 * 5. 说得清为什么不用 Executors.newFixedThreadPool / newCachedThreadPool。
 *
 * 【阅读顺序】
 * parameterWalkThrough() -> submitAndReject() -> shutdownGracefully() -> whyNotExecutors() -> sizing()
 *
 * 【观察点】
 * - submitAndReject() 前 2 个任务占满核心线程，第 3、4 个进队列，第 5、6 个才创建临时线程，
 *   第 7 个直接被拒绝：执行顺序是 core -> queue -> max -> 拒绝策略，队列优先于扩容，这点很反直觉。
 * - 所有任务都阻塞在同一个 CountDownLatch 上，所以能稳定观察 4 个线程 / 队列长度 2 的中间状态。
 * - 线程名是 pool-worker-1..4，而不是 pool-1-thread-1，出问题时一眼能看出是谁。
 *
 * 与前端的心智差异：
 * 前端的“并发控制”基本等于 Promise 池 + 手写队列（比如 p-limit）。
 * Java 的线程池把“池 + 队列 + 拒绝策略 + 线程工厂”做成了标准件，
 * 参数没设对不会报错，只会在流量高峰时表现为“任务堆积 / 内存暴涨 / 队列无界 OOM”。
 */
public final class ThreadPoolDemo {

    private ThreadPoolDemo() {
    }

    public static void run() {
        parameterWalkThrough();
        submitAndReject();
        shutdownGracefully();
        whyNotExecutors();
        sizing();
    }

    // ------------------------------------------------------------------
    // 1. 七大参数逐个解释
    // ------------------------------------------------------------------
    private static void parameterWalkThrough() {
        System.out.println("-- 1. ThreadPoolExecutor 七大参数 --");
        System.out.println("  1) corePoolSize    核心线程数：常驻线程，默认不会被回收（allowCoreThreadTimeOut 可改）");
        System.out.println("  2) maximumPoolSize 最大线程数：队列满了之后才允许扩容到这个数");
        System.out.println("  3) keepAliveTime   非核心线程空闲存活时间：超过就销毁");
        System.out.println("  4) unit            keepAliveTime 的时间单位");
        System.out.println("  5) workQueue       任务队列：有界队列（ArrayBlockingQueue）或无界队列（LinkedBlockingQueue）");
        System.out.println("  6) threadFactory   线程工厂：给线程起名字、设置 daemon、设置优先级");
        System.out.println("  7) handler         拒绝策略：Abort（抛异常）/ CallerRuns（调用者执行）/ Discard / DiscardOldest");
        System.out.println("  任务提交顺序（重要）：核心线程未满 -> 建核心线程；核心满了 -> 进队列；");
        System.out.println("                        队列满了 -> 建临时线程到 max；还满 -> 触发拒绝策略。");
    }

    // ------------------------------------------------------------------
    // 2. 提交任务 + 触发拒绝策略
    // ------------------------------------------------------------------
    private static void submitAndReject() {
        System.out.println("-- 2. 提交任务：core=2、max=4、队列容量=2，第 7 个任务必然被拒绝 --");
        CountDownLatch gate = new CountDownLatch(1); // 所有任务先卡在这里，方便观察池内状态
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2,                                    // corePoolSize：常驻 2 条
                4,                                    // maximumPoolSize：最多 4 条
                5, TimeUnit.SECONDS,                  // keepAliveTime + unit：临时线程空闲 5 秒后回收
                new LinkedBlockingQueue<>(2),         // workQueue：有界队列，容量 2（绝对不能随手用无界）
                new NamedThreadFactory("pool-worker"),// threadFactory：线程名 pool-worker-N
                new ThreadPoolExecutor.AbortPolicy()  // handler：队列和线程都满时抛 RejectedExecutionException
        );

        List<Future<String>> futures = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            final int taskId = i;
            // submit(Callable) 有返回值；提交后任务不会立刻执行，先被核心线程/队列接住
            futures.add(pool.submit(() -> {
                gate.await(); // 等主线程放行
                return "task-" + taskId + " 由 " + Thread.currentThread().getName() + " 完成";
            }));
        }
        sleepQuietly(150);
        System.out.println("  poolSize = " + pool.getPoolSize()
                + "，activeCount = " + pool.getActiveCount()
                + "，queueSize = " + pool.getQueue().size());

        try {
            pool.submit(() -> "task-7");
            System.out.println("  第 7 个任务居然提交成功了（不应出现）");
        } catch (RejectedExecutionException e) {
            System.out.println("  第 7 个任务被拒绝：RejectedExecutionException（AbortPolicy 的默认行为）");
        }

        gate.countDown(); // 放行所有任务
        for (Future<String> future : futures) {
            try {
                System.out.println("  " + future.get(3, TimeUnit.SECONDS));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                System.out.println("  任务异常：" + e.getCause());
            } catch (java.util.concurrent.TimeoutException e) {
                System.out.println("  取结果超时");
            }
        }

        pool.shutdown();
        try {
            // 生产环境建议给一个明确的等待上限，超时就记录告警并考虑 shutdownNow
            boolean terminated = pool.awaitTermination(5, TimeUnit.SECONDS);
            System.out.println("  线程池是否已终止：" + terminated + "，isTerminated = " + pool.isTerminated());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------
    // 3. 优雅关闭
    // ------------------------------------------------------------------
    private static void shutdownGracefully() {
        System.out.println("-- 3. shutdown 与 awaitTermination --");
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                1, 1, 0, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(10),
                new NamedThreadFactory("close-worker"),
                new ThreadPoolExecutor.AbortPolicy());
        pool.execute(() -> System.out.println("  [close-worker-1] 关闭前正在执行的任务"));
        pool.shutdown();      // 不再接收新任务，已提交的继续执行完
        System.out.println("  shutdown() 之后 isShutdown = " + pool.isShutdown());
        try {
            pool.execute(() -> System.out.println("  不应该执行"));
        } catch (RejectedExecutionException e) {
            System.out.println("  shutdown() 之后再提交任务 -> RejectedExecutionException");
        }
        try {
            pool.awaitTermination(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.out.println("  区别：shutdown() 温和，等已提交任务做完；shutdownNow() 中断工作线程并返回队列里没跑的任务。");
    }

    // ------------------------------------------------------------------
    // 4. 为什么不用 Executors 的工厂方法
    // ------------------------------------------------------------------
    private static void whyNotExecutors() {
        System.out.println("-- 4. 为什么阿里规范禁止用 Executors.newFixedThreadPool --");
        System.out.println("  newFixedThreadPool / newSingleThreadExecutor：队列是 LinkedBlockingQueue（容量 Integer.MAX_VALUE），");
        System.out.println("  任务堆积时队列无限增长 -> 堆内存被吃掉 -> OutOfMemoryError: Java heap space。");
        System.out.println("  newCachedThreadPool：maximumPoolSize = Integer.MAX_VALUE，可能创建海量线程 -> OutOfMemoryError: unable to create native thread。");
        System.out.println("  newScheduledThreadPool：同样是 DelayedWorkQueue 无界。");
        System.out.println("  正确做法：new ThreadPoolExecutor(...) 显式指定有界队列 + 明确的拒绝策略，并用 ThreadFactory 命名。");
    }

    // ------------------------------------------------------------------
    // 5. 线程数怎么定
    // ------------------------------------------------------------------
    private static void sizing() {
        System.out.println("-- 5. 线程池参数估算 --");
        System.out.println("  CPU 密集（纯计算）：线程数 ≈ CPU 核数 + 1，再大只会增加上下文切换开销。");
        System.out.println("  IO 密集（查库、调接口）：线程数 ≈ CPU 核数 * (1 + 平均等待时间 / 平均计算时间)，");
        System.out.println("  经验值 2N ~ 4N（N = 核数），本机 N = " + Runtime.getRuntime().availableProcessors() + "。");
        System.out.println("  真实做法：先按公式给初值，再用压测调；同时监控队列长度、拒绝次数、任务耗时 P99。");
        System.out.println("  注意：线程池不是越大越好，线程之间会争抢 CPU 与连接池，反而把整体吞吐拖低。");
    }

    // ------------------------------------------------------------------
    // 自定义线程工厂
    // ------------------------------------------------------------------
    private static final class NamedThreadFactory implements ThreadFactory {

        private final AtomicInteger sequence = new AtomicInteger(1);
        private final String prefix;

        NamedThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, prefix + "-" + sequence.getAndIncrement());
            thread.setDaemon(false); // 业务线程池必须是用户线程，否则 JVM 退出时任务会被直接丢掉
            return thread;
        }
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------
    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
