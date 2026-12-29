package com.javastudy.stage04.practice;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 【本节目标】
 * 用 5 个任务检验阶段 4 的核心能力：线程协作、线程池 + 异步编排、并发限流、阻塞队列、可见性修复。
 *
 * 【阅读顺序】
 * 先自己实现 task1() ~ task5()，全部跑通后再对照文件末尾的「参考答案」。
 * Main 里运行的是 runAnswers()（参考答案），不是你的 TODO。
 *
 * 【观察点】
 * - 每个任务都必须能在几秒内结束：所有等待都要带超时，所有循环都要有上限或明确的终止条件。
 * - 交替打印要求严格交替（1,2,3,...,100），不是“能打印出 100 个数就行”。
 * - 第 5 题是“修复可见性 bug”，改完之后打印的计数应该远小于上限。
 *
 * 与前端的心智差异：
 * 前端的这类需求通常用 Promise 链 / p-limit / async 队列解决，写错了顶多是“慢”；
 * Java 里写错了是“卡死”或“数据错乱”，而且很难复现，所以必须刻意练习超时与终止条件。
 */
public final class Stage04Practice {

    private Stage04Practice() {
    }

    // ==================================================================
    // ===== 动手任务（TODO）=====
    // ==================================================================

    /**
     * 任务 1：用两个线程交替打印 1 ~ 100。
     * 要求：odd-printer 打印奇数、even-printer 打印偶数，输出必须严格是 1,2,3,...,100。
     * 提示：synchronized + wait/notifyAll，或者两个 Semaphore 互相传递许可。
     */
    public static void task1() {
        // TODO: 在这里实现
        throw new UnsupportedOperationException("任务 1 未完成：两个线程交替打印 1~100");
    }

    /**
     * 任务 2：用线程池 + CompletableFuture 并发调用 3 个模拟接口并汇总结果。
     * 要求：三个模拟接口分别耗时 120ms / 150ms / 100ms，总耗时应该在 150ms 左右而不是 370ms；
     *      必须使用自定义线程池（给线程起名），并且带超时。
     */
    public static void task2() {
        // TODO: 在这里实现
        throw new UnsupportedOperationException("任务 2 未完成：并发调用 3 个接口并汇总");
    }

    /**
     * 任务 3：用 Semaphore 实现“最多 3 个并发”的下载器。
     * 要求：提交 8 个下载任务，每个耗时 100ms，过程中打印当前并发数，最后打印观测到的最大并发（应为 3）。
     */
    public static void task3() {
        // TODO: 在这里实现
        throw new UnsupportedOperationException("任务 3 未完成：Semaphore 限流下载器");
    }

    /**
     * 任务 4：用 BlockingQueue 实现生产者-消费者。
     * 要求：队列容量 3，生产者放 8 条消息后放一个结束标记，消费者取到结束标记就退出，两个线程都要正常结束。
     */
    public static void task4() {
        // TODO: 在这里实现
        throw new UnsupportedOperationException("任务 4 未完成：BlockingQueue 生产者消费者");
    }

    /**
     * 任务 5：修复下面这段有可见性 bug 的代码。
     *
     * <pre>
     * static boolean running = true;
     * static long count = 0;
     *
     * // 线程 A
     * while (running) { count++; }
     *
     * // 主线程
     * Thread.sleep(50);
     * running = false;
     * </pre>
     *
     * 要求：修复后 worker 线程能在主线程把 running 置为 false 后很快退出，
     *      并打印它实际自增了多少次；仍然保留一个次数的上限，避免极端情况下卡死。
     */
    public static void task5() {
        // TODO: 在这里实现
        throw new UnsupportedOperationException("任务 5 未完成：修复可见性 bug");
    }

    public static void main(String[] args) {
        Runnable[] tasks = {
                Stage04Practice::task1,
                Stage04Practice::task2,
                Stage04Practice::task3,
                Stage04Practice::task4,
                Stage04Practice::task5
        };
        for (int i = 0; i < tasks.length; i++) {
            System.out.println("-- 任务 " + (i + 1) + " --");
            try {
                tasks[i].run();
            } catch (UnsupportedOperationException e) {
                System.out.println("  还没做：" + e.getMessage());
            } catch (RuntimeException e) {
                System.out.println("  运行出错：" + e);
            }
        }
        System.out.println();
        System.out.println("做完后对照文件末尾的「参考答案」，或者直接运行 runAnswers() 看老师写的版本。");
    }

    // ==================================================================
    // ===== 参考答案 =====
    // ==================================================================

    public static void runAnswers() {
        System.out.println("[practice] 下面执行的是参考答案（先自己写，再对照）");
        runSafely("参考 1：两个线程交替打印 1~100", Stage04Practice::answer1);
        runSafely("参考 2：并发调用 3 个模拟接口并汇总", Stage04Practice::answer2);
        runSafely("参考 3：Semaphore 实现最多 3 个并发的下载器", Stage04Practice::answer3);
        runSafely("参考 4：BlockingQueue 实现生产者消费者", Stage04Practice::answer4);
        runSafely("参考 5：修复可见性 bug", Stage04Practice::answer5);
    }

    private static void runSafely(String title, Runnable action) {
        System.out.println("-- " + title + " --");
        try {
            action.run();
        } catch (RuntimeException e) {
            System.out.println("  执行失败：" + e);
        }
    }

    // ------------------------------------------------------------------
    // 参考 1
    // ------------------------------------------------------------------
    private static void answer1() {
        Object lock = new Object();
        int[] next = {1};
        Thread odd = new Thread(() -> printTurn(lock, next, true), "odd-printer");
        Thread even = new Thread(() -> printTurn(lock, next, false), "even-printer");
        odd.start();
        even.start();
        joinQuietly(odd, 5000);
        joinQuietly(even, 5000);
        System.out.println();
    }

    /**
     * 严格交替的关键：判断“现在该不该我打印”，不该就 wait 让别人先打印。
     * wait 必须写在循环里，且带超时兜底；否则一旦 notify 丢失或条件判断出错就会永久挂起。
     */
    private static void printTurn(Object lock, int[] next, boolean oddTurn) {
        // 用绝对截止时间兜底：即使出现意料之外的等待，也保证 5 秒内一定退出
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            synchronized (lock) {
                if (next[0] > 100) {
                    lock.notifyAll();
                    return;
                }
                boolean isOdd = next[0] % 2 == 1;
                if (isOdd == oddTurn) {
                    System.out.print(next[0] + (next[0] == 100 ? "" : ","));
                    next[0]++;
                    lock.notifyAll();
                } else {
                    try {
                        lock.wait(200);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        }
        if (next[0] <= 100) {
            System.out.print("（等待超时，主动退出）");
        }
    }

    // ------------------------------------------------------------------
    // 参考 2
    // ------------------------------------------------------------------
    private static void answer2() {
        ExecutorService pool = Executors.newFixedThreadPool(3, namedFactory("api-caller"));
        try {
            long start = System.nanoTime();
            CompletableFuture<String> user = CompletableFuture.supplyAsync(() -> mockApi("用户服务", 120), pool);
            CompletableFuture<String> order = CompletableFuture.supplyAsync(() -> mockApi("订单服务", 150), pool);
            CompletableFuture<String> coupon = CompletableFuture.supplyAsync(() -> mockApi("券服务", 100), pool);

            CompletableFuture<Void> all = CompletableFuture.allOf(user, order, coupon);
            all.orTimeout(3, TimeUnit.SECONDS).join(); // 整体超时，避免任何一个接口卡住拖死主线程

            String summary = user.join() + " | " + order.join() + " | " + coupon.join();
            long cost = (System.nanoTime() - start) / 1_000_000;
            System.out.println("  汇总：" + summary);
            System.out.println("  总耗时 ≈ " + cost + "ms（串行需要 370ms，并行约等于最慢的那个）");
        } catch (RuntimeException e) {
            System.out.println("  聚合失败：" + e);
        } finally {
            pool.shutdown();
            awaitQuietly(pool, 3, TimeUnit.SECONDS);
        }
    }

    // ------------------------------------------------------------------
    // 参考 3
    // ------------------------------------------------------------------
    private static void answer3() {
        Semaphore semaphore = new Semaphore(3); // 只发 3 张许可证
        AtomicInteger running = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(8, namedFactory("downloader"));
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 1; i <= 8; i++) {
                final int downloadId = i;
                futures.add(pool.submit(() -> {
                    try {
                        semaphore.acquire();
                        try {
                            int now = running.incrementAndGet();
                            peak.accumulateAndGet(now, Math::max);
                            System.out.println("  [下载 " + downloadId + "] 开始，当前并发 = " + now);
                            Thread.sleep(100);
                        } finally {
                            running.decrementAndGet();
                            semaphore.release(); // 一定要在 finally 里还许可证
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return null;
                }));
            }
            for (Future<?> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            System.out.println("  下载任务失败：" + e);
        } finally {
            pool.shutdown();
            awaitQuietly(pool, 3, TimeUnit.SECONDS);
        }
        System.out.println("  观测到的最大并发 = " + peak.get() + "（应该正好是 3）");
    }

    // ------------------------------------------------------------------
    // 参考 4
    // ------------------------------------------------------------------
    private static void answer4() {
        BlockingQueue<String> queue = new ArrayBlockingQueue<>(3);

        Thread producer = new Thread(() -> {
            try {
                for (int i = 1; i <= 8; i++) {
                    queue.put("msg-" + i); // 队列满时自动阻塞，不用自己写 wait
                    System.out.println("  [producer] 放入 msg-" + i + "，队列大小 = " + queue.size());
                }
                queue.put("END");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "bq-producer");

        Thread consumer = new Thread(() -> {
            try {
                while (true) {
                    String item = queue.take(); // 队列空时自动阻塞
                    if ("END".equals(item)) {
                        System.out.println("  [consumer] 收到结束标记，退出");
                        return;
                    }
                    System.out.println("  [consumer] 取出 " + item + "，队列大小 = " + queue.size());
                    Thread.sleep(30);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "bq-consumer");

        producer.start();
        consumer.start();
        joinQuietly(producer, 5000);
        joinQuietly(consumer, 5000);
        System.out.println("  BlockingQueue 已经把 wait/notify 封装好了，业务代码里不要再手写 wait。");
    }

    // ------------------------------------------------------------------
    // 参考 5
    // ------------------------------------------------------------------
    private static void answer5() {
        VisibilityFlag flag = new VisibilityFlag();
        long limit = 200_000_000L;
        long[] counted = {0};
        Thread worker = new Thread(() -> {
            while (flag.running && counted[0] < limit) {
                counted[0]++;
            }
        }, "visibility-worker");
        worker.setDaemon(true);
        worker.start();

        sleepQuietly(50);
        flag.running = false; // 因为字段是 volatile，worker 很快就能看到
        joinQuietly(worker, 3000);

        System.out.println("  worker 自增次数 = " + counted[0] + "（远小于上限 " + limit + "，说明及时看到了 false）");
        System.out.println("  修复要点：1) running 用 volatile 修饰；2) 循环保留次数上限，避免任何情况下卡死；");
        System.out.println("           3) 更严谨的做法是用 AtomicBoolean 或直接用 Thread.interrupt() 的标识位。");
    }

    /** 参考 5 的被修复对象：把 boolean 改成 volatile。 */
    private static final class VisibilityFlag {

        volatile boolean running = true;
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------
    private static String mockApi(String name, long sleepMillis) {
        try {
            Thread.sleep(sleepMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return name + " 被中断";
        }
        return name + " OK(" + Thread.currentThread().getName() + ")";
    }

    private static ThreadFactory namedFactory(String prefix) {
        AtomicInteger sequence = new AtomicInteger(1);
        return runnable -> new Thread(runnable, prefix + "-" + sequence.getAndIncrement());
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

    private static void awaitQuietly(ExecutorService pool, long timeout, TimeUnit unit) {
        try {
            if (!pool.awaitTermination(timeout, unit)) {
                System.out.println("  警告：线程池没有在超时时间内结束");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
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
