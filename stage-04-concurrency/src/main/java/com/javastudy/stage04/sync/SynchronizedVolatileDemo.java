package com.javastudy.stage04.sync;

/**
 * 【本节目标】
 * 1. 亲眼看到“竞态条件”：多个线程执行 count++，最终结果小于预期，理解“原子性”缺失。
 * 2. 用 synchronized 修复竞态，理解对象锁 / 类锁的区别。
 * 3. 亲眼看到“可见性”问题：一个线程改标志位，另一个线程可能永远读不到；volatile 修好它。
 * 4. 记住 volatile 不保证原子性：volatile int count++ 仍然会丢更新。
 *
 * 【阅读顺序】
 * raceCondition() -> syncFixesRace() -> visibility() -> volatileNotAtomic() -> objectLockVsClassLock()
 *
 * 【观察点】
 * - raceCondition 每次运行丢的数量都不一样，这本身说明结果依赖线程调度；
 *   如果某次刚好没丢，多跑几次。
 * - visibility 里，非 volatile 版本可能“跑满上限”才退出（循环被 JIT 优化成只读一次），
 *   volatile 版本几百毫秒内就退出了。差异不是玄学，是 Java 内存模型（JMM）决定的。
 * - objectLockVsClassLock 的耗时：对象锁 100ms 左右（并行），类锁 200ms 左右（串行）。
 *
 * 与前端的心智差异：
 * JS 里你写 `count++` 绝对不需要考虑别的代码同时改它——因为只有一条线程。
 * Java 里 `count++` 会被编译成“读 -> 加一 -> 写回”三条指令，中间可能被任何线程插进来，
 * 这就是原子性问题。前端对应的经验是“多个 async 回调并发修改同一份 store 状态”，
 * 但 JS 至少不会真正并行，只是交错；Java 是物理上并行。
 */
public final class SynchronizedVolatileDemo {

    /** 线程数：机器核数少也没关系，这些线程会被操作系统轮流调度。 */
    private static final int THREADS = 8;
    /** 每个线程累加次数。 */
    private static final int LOOPS = 50_000;
    /** 期望结果 = 线程数 * 每线程次数。 */
    private static final int EXPECTED = THREADS * LOOPS;

    private SynchronizedVolatileDemo() {
    }

    public static void run() {
        raceCondition();
        syncFixesRace();
        visibility();
        volatileNotAtomic();
        objectLockVsClassLock();
    }

    // ------------------------------------------------------------------
    // 1. 竞态条件：count++ 不是原子操作
    // ------------------------------------------------------------------
    private static void raceCondition() {
        System.out.println("-- 1. 竞态条件：8 个线程各执行 5 万次自增，期望 " + EXPECTED + " --");
        int actual = runIncrement(new UnsafeCounter());
        System.out.println("  无锁结果 = " + actual + "，丢失 " + (EXPECTED - actual) + " 次更新"
                + (actual == EXPECTED ? "（这次侥幸没丢，重跑几次就能看到）" : ""));
        System.out.println("  原因：count++ = 读 -> 加一 -> 写回，两条线程可能读到同一个旧值，");
        System.out.println("        然后各自写回“旧值+1”，其中一次更新就被覆盖了。");
    }

    // ------------------------------------------------------------------
    // 2. synchronized 修复竞态
    // ------------------------------------------------------------------
    private static void syncFixesRace() {
        System.out.println("-- 2. 用 synchronized 修复：同一时刻只有一个线程能进入临界区 --");
        int actual = runIncrement(new SynchronizedCounter());
        System.out.println("  加锁结果 = " + actual + "，与期望一致？" + (actual == EXPECTED));
        System.out.println("  代价：串行化后吞吐下降，所以临界区要尽可能小（只包住真正需要保护的几行）。");
    }

    // ------------------------------------------------------------------
    // 3. 可见性：volatile 前后对比
    // ------------------------------------------------------------------
    private static void visibility() {
        System.out.println("-- 3. 可见性：一个线程改标志位，另一个线程循环等待 --");
        runVisibility(new PlainFlagBox(), "普通 boolean（无 volatile）");
        runVisibility(new VolatileFlagBox(), "volatile boolean");
        System.out.println("  说明：普通字段可能被 JIT 优化成“只读一次、缓存到寄存器”，于是永远看不到修改；");
        System.out.println("        volatile 强制每次读写都走主内存，并禁止指令重排，因此循环能及时退出。");
    }

    /**
     * 跑一次可见性实验。worker 线程一边自增一边检查标志位，主线程 50ms 后把标志位设为 false 并等它退出。
     * 必须设置上限，否则“看不到标志位”的版本会一直跑下去，程序看起来像卡死。
     */
    private static void runVisibility(FlagBox box, String label) {
        final long limit = 200_000_000L;
        long[] counted = {0};
        Thread worker = new Thread(() -> {
            while (box.isRunning() && counted[0] < limit) {
                counted[0]++;
            }
        }, "visibility-worker");
        worker.setDaemon(true); // 万一 JIT 把循环优化得异常耐跑，也不至于拖住 JVM 退出
        worker.start();
        sleepQuietly(50); // 让 worker 先跑一会儿，给 JIT 编译（C2 逃逸/提升优化）留出机会
        box.stop();
        long deadline = System.currentTimeMillis() + 5000;
        while (worker.isAlive() && System.currentTimeMillis() < deadline) {
            sleepQuietly(10);
        }
        if (worker.isAlive()) {
            worker.interrupt(); // 循环体不检查中断标志，这里只是尽力而为；上限保证它一定会结束
            joinQuietly(worker, 1500);
        }
        if (counted[0] >= limit) {
            System.out.println("  " + label + "：count = " + counted[0] + "（跑满上限 → 循环里始终没看到 false）");
        } else {
            System.out.println("  " + label + "：count = " + counted[0] + "（提前退出 → 读到了最新的 false）");
        }
    }

    // ------------------------------------------------------------------
    // 4. volatile 不保证原子性
    // ------------------------------------------------------------------
    private static void volatileNotAtomic() {
        System.out.println("-- 4. volatile 只保证可见性，不保证原子性 --");
        int actual = runIncrement(new VolatileCounter());
        System.out.println("  volatile int count++ 结果 = " + actual + "，丢失 " + (EXPECTED - actual) + " 次更新");
        System.out.println("  结论：需要“可见性 + 原子性”时用 synchronized 或 AtomicInteger / LongAdder；");
        System.out.println("        volatile 只适合“一个线程写、多个线程读”的状态标志。");
    }

    // ------------------------------------------------------------------
    // 5. 对象锁 vs 类锁
    // ------------------------------------------------------------------
    private static void objectLockVsClassLock() {
        System.out.println("-- 5. 对象锁 vs 类锁 --");
        SharedResource first = new SharedResource();
        SharedResource second = new SharedResource();

        long objectLockMillis = measureMillis(
                () -> first.instanceWork(),
                () -> second.instanceWork());
        System.out.println("  对象锁：两个不同实例的 synchronized 方法耗时 " + objectLockMillis
                + "ms（≈100ms 说明两把不同的锁，可以并行）");

        long classLockMillis = measureMillis(
                SharedResource::staticWork,
                SharedResource::staticWork);
        System.out.println("  类锁：static synchronized 方法耗时 " + classLockMillis
                + "ms（≈200ms 说明所有实例共用 SharedResource.class 这一把锁，串行）");
        System.out.println("  记忆点：synchronized 实例方法 = synchronized(this)；synchronized static 方法");
        System.out.println("          = synchronized(SharedResource.class)。");
    }

    private static long measureMillis(Runnable task1, Runnable task2) {
        long start = System.nanoTime();
        Thread thread1 = new Thread(task1, "lock-1");
        Thread thread2 = new Thread(task2, "lock-2");
        thread1.start();
        thread2.start();
        joinQuietly(thread1, 3000);
        joinQuietly(thread2, 3000);
        return (System.nanoTime() - start) / 1_000_000;
    }

    // ------------------------------------------------------------------
    // 被测的计数器实现
    // ------------------------------------------------------------------
    private interface Incrementer {

        void increment();

        int value();
    }

    /**
     * 故意放大竞态窗口：把“读-改-写”三步拆开，中间插入 Thread.yield()。
     * 真实的 count++ 也是这三步，只是窗口更小；这里只是让它稳定复现问题。
     */
    private static final class UnsafeCounter implements Incrementer {

        private int count;

        @Override
        public void increment() {
            int current = count; // ① 读
            Thread.yield();      // 模拟“读之后被别的线程插队”，真实场景可能是 IO 或计算耗时
            count = current + 1; // ② 写回：可能覆盖别人刚写进去的值
        }

        @Override
        public int value() {
            return count;
        }
    }

    private static final class SynchronizedCounter implements Incrementer {

        private int count;

        @Override
        public synchronized void increment() {
            count++;
        }

        @Override
        public synchronized int value() {
            return count;
        }
    }

    private static final class VolatileCounter implements Incrementer {

        private volatile int count;

        @Override
        public void increment() {
            count++; // volatile 只保证“每次都去主内存读/写”，三步之间仍然可以被插入
        }

        @Override
        public int value() {
            return count;
        }
    }

    private interface FlagBox {

        boolean isRunning();

        void stop();
    }

    private static final class PlainFlagBox implements FlagBox {

        private boolean running = true;

        @Override
        public boolean isRunning() {
            return running;
        }

        @Override
        public void stop() {
            running = false;
        }
    }

    private static final class VolatileFlagBox implements FlagBox {

        private volatile boolean running = true;

        @Override
        public boolean isRunning() {
            return running;
        }

        @Override
        public void stop() {
            running = false;
        }
    }

    /** 用来演示对象锁和类锁。 */
    private static final class SharedResource {

        synchronized void instanceWork() {
            sleepQuietly(100);
        }

        static synchronized void staticWork() {
            sleepQuietly(100);
        }
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------
    private static int runIncrement(Incrementer counter) {
        Thread[] threads = new Thread[THREADS];
        for (int i = 0; i < THREADS; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < LOOPS; j++) {
                    counter.increment();
                }
            }, "counter-worker-" + (i + 1));
        }
        for (Thread thread : threads) {
            thread.start();
        }
        for (Thread thread : threads) {
            joinQuietly(thread, 10_000);
        }
        return counter.value();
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

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
