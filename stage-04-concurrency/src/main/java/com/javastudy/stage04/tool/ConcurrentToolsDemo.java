package com.javastudy.stage04.tool;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

/**
 * 【本节目标】
 * 1. CountDownLatch：主线程等 N 个任务全部完成（一次性，不能复用）。
 * 2. CyclicBarrier：N 个线程互相等到齐再一起走（可复用，跑多轮）。
 * 3. Semaphore：限制同时执行的并发数（限流、连接池）。
 * 4. AtomicInteger 与 LongAdder 的性能差异与适用场景。
 * 5. ConcurrentHashMap.computeIfAbsent 的原子性；CopyOnWriteArrayList 的“快照读”。
 *
 * 【阅读顺序】
 * countDownLatch() -> cyclicBarrier() -> semaphore() -> atomicVsLongAdder()
 * -> concurrentHashMap() -> copyOnWriteList()
 *
 * 【观察点】
 * - CountDownLatch 的 await 带超时，打印出“是否全部完成”。
 * - CyclicBarrier 跑两轮，说明它能被复用；每轮都打印“三人到齐，统一出发”。
 * - Semaphore 观测到的最大并发是 2，绝不会是 3。
 * - LongAdder 通常比 AtomicInteger 快（分段累加，减少 CAS 自旋），但 sum() 不是强一致快照。
 * - CopyOnWriteArrayList 的迭代器拿到的是旧快照，遍历时看不到后来 add 的元素，也不会抛异常。
 *
 * 与前端的心智差异：
 * 前端用 Promise.all 等待全部、用 p-limit 限流、用 immer/不可变数据避免共享修改；
 * Java 的 CountDownLatch / Semaphore / CopyOnWriteArrayList 是这些模式的“线程级原语”，
 * 区别是它们真的会阻塞线程（而不是挂起微任务），所以每一个等待都必须想清楚超时。
 */
public final class ConcurrentToolsDemo {

    private ConcurrentToolsDemo() {
    }

    public static void run() {
        countDownLatch();
        cyclicBarrier();
        semaphore();
        atomicVsLongAdder();
        concurrentHashMap();
        copyOnWriteList();
    }

    // ------------------------------------------------------------------
    // 1. CountDownLatch：一个（或多个）线程等 N 个线程干完
    // ------------------------------------------------------------------
    private static void countDownLatch() {
        System.out.println("-- 1. CountDownLatch：主线程等 3 个任务完成 --");
        CountDownLatch latch = new CountDownLatch(3);
        for (int i = 1; i <= 3; i++) {
            final int taskId = i;
            new Thread(() -> {
                try {
                    sleepQuietly(taskId * 50L);
                    System.out.println("  [task-" + taskId + "] 执行完毕，countDown()");
                } finally {
                    latch.countDown(); // 必须放在 finally，否则任务异常会让主线程永远等下去
                }
            }, "latch-task-" + taskId).start();
        }
        try {
            boolean finished = latch.await(3, TimeUnit.SECONDS);
            System.out.println("  [main] 等待结果 = " + finished + "，剩余计数 = " + latch.getCount());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.out.println("  注意：CountDownLatch 是一次性的，计数归零后不能重置；需要复用请用 CyclicBarrier 或 Phaser。");
    }

    // ------------------------------------------------------------------
    // 2. CyclicBarrier：N 个线程互相等待，到齐后一起继续（可复用）
    // ------------------------------------------------------------------
    private static void cyclicBarrier() {
        System.out.println("-- 2. CyclicBarrier：3 人集合再出发，跑 2 轮 --");
        CyclicBarrier barrier = new CyclicBarrier(3,
                () -> System.out.println("  [barrier] 三人到齐，统一出发"));
        for (int round = 1; round <= 2; round++) {
            Thread[] runners = new Thread[3];
            for (int i = 0; i < 3; i++) {
                final int runnerId = i + 1;
                final int currentRound = round;
                runners[i] = new Thread(() -> {
                    try {
                        sleepQuietly(runnerId * 40L); // 每个人到达时间不同
                        System.out.println("  [第 " + currentRound + " 轮] 选手" + runnerId + " 到达集合点");
                        barrier.await(3, TimeUnit.SECONDS);
                        System.out.println("  [第 " + currentRound + " 轮] 选手" + runnerId + " 出发");
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } catch (TimeoutException | BrokenBarrierException e) {
                        System.out.println("  [第 " + currentRound + " 轮] 选手" + runnerId + " 等待失败：" + e);
                    }
                }, "runner-" + currentRound + "-" + runnerId);
            }
            for (Thread runner : runners) {
                runner.start();
            }
            for (Thread runner : runners) {
                joinQuietly(runner, 5000);
            }
        }
        System.out.println("  区别：CountDownLatch 是“等别人做完”，CyclicBarrier 是“大家互相等齐了一起走”。");
    }

    // ------------------------------------------------------------------
    // 3. Semaphore：限流，最多 2 个并发
    // ------------------------------------------------------------------
    private static void semaphore() {
        System.out.println("-- 3. Semaphore：限流 2 个并发（6 个下载任务）--");
        Semaphore semaphore = new Semaphore(2);
        AtomicInteger concurrent = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(6, namedFactory("download"));

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            final int downloadId = i;
            futures.add(pool.submit(() -> {
                try {
                    semaphore.acquire(); // 拿不到许可证就阻塞等待
                    try {
                        int now = concurrent.incrementAndGet();
                        peak.accumulateAndGet(now, Math::max);
                        System.out.println("  [download-" + downloadId + "] 开始，当前并发 = " + now
                                + "，线程 = " + Thread.currentThread().getName());
                        Thread.sleep(80);
                    } finally {
                        concurrent.decrementAndGet();
                        semaphore.release(); // 必须 release，否则许可证泄漏，后面的任务永远进不来
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return null;
            }));
        }
        for (Future<?> future : futures) {
            try {
                future.get(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                System.out.println("  任务异常：" + e);
            }
        }
        pool.shutdown();
        awaitQuietly(pool, 3, TimeUnit.SECONDS);
        System.out.println("  观测到的最大并发 = " + peak.get() + "（一定不超过 2）");
    }

    // ------------------------------------------------------------------
    // 4. AtomicInteger vs LongAdder
    // ------------------------------------------------------------------
    private static void atomicVsLongAdder() {
        System.out.println("-- 4. AtomicInteger vs LongAdder：4 线程各累加 20 万次 --");
        int threads = 4;
        int loops = 200_000;

        AtomicInteger atomic = new AtomicInteger();
        long atomicStart = System.nanoTime();
        runConcurrently(threads, loops, () -> atomic.incrementAndGet(), "atomic-worker");
        long atomicMillis = (System.nanoTime() - atomicStart) / 1_000_000;
        System.out.println("  AtomicInteger：结果 = " + atomic.get() + "，耗时 = " + atomicMillis + "ms");

        LongAdder adder = new LongAdder();
        long adderStart = System.nanoTime();
        runConcurrently(threads, loops, () -> adder.increment(), "adder-worker");
        long adderMillis = (System.nanoTime() - adderStart) / 1_000_000;
        System.out.println("  LongAdder    ：结果 = " + adder.sum() + "，耗时 = " + adderMillis + "ms");
        System.out.println("  LongAdder 把热点拆成多个 Cell 分段累加，写竞争小；但 sum() 是“近似值”，");
        System.out.println("  统计类场景（QPS 计数、监控埋点）优先 LongAdder，需要强一致的序号/状态还是用 Atomic*。");
    }

    // ------------------------------------------------------------------
    // 5. ConcurrentHashMap.computeIfAbsent 的原子性
    // ------------------------------------------------------------------
    private static void concurrentHashMap() {
        System.out.println("-- 5. ConcurrentHashMap.computeIfAbsent：8 个线程抢同一个 key --");
        ConcurrentHashMap<String, String> cache = new ConcurrentHashMap<>();
        AtomicInteger computedTimes = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(8, namedFactory("chm"));
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            // 注意这里写成带 return 的块，确保解析到 submit(Callable)，
            // 否则 `submit(() -> map.computeIfAbsent(...))` 会同时匹配 Runnable 与 Callable，编译期歧义。
            futures.add(pool.submit(() -> {
                return cache.computeIfAbsent("config", key -> {
                    computedTimes.incrementAndGet();
                    sleepQuietly(50); // 模拟一次“远程加载”，注意不要在里面做长时间阻塞操作
                    return "value-of-" + key;
                });
            }));
        }
        String first = null;
        for (Future<String> future : futures) {
            try {
                String value = future.get(5, TimeUnit.SECONDS);
                if (first == null) {
                    first = value;
                }
                if (!first.equals(value)) {
                    System.out.println("  出现了不一致的结果：" + value);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                System.out.println("  任务异常：" + e);
            }
        }
        pool.shutdown();
        awaitQuietly(pool, 3, TimeUnit.SECONDS);
        System.out.println("  8 个线程拿到的值相同 = " + (first != null) + "，映射函数实际执行次数 = "
                + computedTimes.get() + "（原子操作保证只算一次）");
        System.out.println("  对比：先 get 再判断 null 再 put 的写法在并发下会重复计算、甚至互相覆盖。");
    }

    // ------------------------------------------------------------------
    // 6. CopyOnWriteArrayList：读多写少
    // ------------------------------------------------------------------
    private static void copyOnWriteList() {
        System.out.println("-- 6. CopyOnWriteArrayList：迭代器是旧快照 --");
        CopyOnWriteArrayList<String> list = new CopyOnWriteArrayList<>();
        list.add("a");
        list.add("b");
        Iterator<String> snapshot = list.iterator();
        list.add("c"); // 写操作会复制整个数组，旧迭代器看不到新元素

        StringBuilder saw = new StringBuilder();
        while (snapshot.hasNext()) {
            saw.append(snapshot.next()).append(' ');
        }
        System.out.println("  迭代过程中看到：" + saw.toString().trim() + "（没有 c，也不会抛 ConcurrentModificationException）");
        System.out.println("  当前 list.size() = " + list.size());
        System.out.println("  适用：监听器列表、白名单等“读远多于写”的场景；写多时每次 add 都要复制数组，性能很差。");
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------
    private static void runConcurrently(int threads, int loops, Runnable action, String namePrefix) {
        Thread[] workers = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            workers[i] = new Thread(() -> {
                for (int j = 0; j < loops; j++) {
                    action.run();
                }
            }, namePrefix + "-" + (i + 1));
        }
        for (Thread worker : workers) {
            worker.start();
        }
        for (Thread worker : workers) {
            joinQuietly(worker, 10_000);
        }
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
