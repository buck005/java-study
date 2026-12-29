package com.javastudy.stage04.sync;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 【本节目标】
 * 1. 复现一个“经典死锁”：两条线程以相反顺序获取两把锁，互相等待。
 * 2. 用 ThreadMXBean.findDeadlockedThreads() 在程序里检测死锁并打印线程栈（等价于 jstack 的核心能力）。
 * 3. 掌握两种修复思路：固定加锁顺序、减少锁粒度（以及 tryLock 超时兜底）。
 *
 * 【阅读顺序】
 * reproduceAndDetect() -> fixByOrdering() -> fixBySmallerLock() -> fixByTryLock()
 *
 * 【观察点】
 * - reproduceAndDetect() 里第 100ms 时，deadlock-1 持有 A 等 B，deadlock-2 持有 B 等 A，形成环路。
 * - 为了“能看到死锁但程序能退出”，死锁线程被设为 daemon（守护线程），JVM 不会等它们结束。
 * - 修复版打印的是“两把锁都拿到、转账完成”，说明环路被打破。
 *
 * 与前端的心智差异：
 * JS 里死锁的近似物是“两个 await 互相等待 + 回调永远不触发”，但因为只有一个线程，
 * 你能在 DevTools 的 Performance 面板里看到“空转”；Java 的死锁是两条线程真的互相占着资源不放，
 * 只能靠 jstack / ThreadMXBean 把线程栈抓出来看“谁在等谁”。
 */
public final class DeadlockDemo {

    private DeadlockDemo() {
    }

    public static void run() {
        reproduceAndDetect();
        fixByOrdering();
        fixBySmallerLock();
        fixByTryLock();
    }

    // ------------------------------------------------------------------
    // 1. 复现死锁 + 检测
    // ------------------------------------------------------------------
    private static void reproduceAndDetect() {
        System.out.println("-- 1. 复现死锁并用 ThreadMXBean 检测 --");
        Object lockA = new Object();
        Object lockB = new Object();

        Thread first = new Thread(() -> {
            synchronized (lockA) {
                sleepQuietly(100); // 睡够时间，确保对方已经拿到 lockB
                synchronized (lockB) {
                    System.out.println("  [deadlock-1] 同时拿到 A 和 B（正常流程不会出现这行）");
                }
            }
        }, "deadlock-1");

        Thread second = new Thread(() -> {
            synchronized (lockB) {
                sleepQuietly(100);
                synchronized (lockA) {
                    System.out.println("  [deadlock-2] 同时拿到 A 和 B（正常流程不会出现这行）");
                }
            }
        }, "deadlock-2");

        // 设为守护线程：这样即使它们永远卡死，JVM 也能在 main 结束后正常退出。
        // 否则你会看到程序“跑完了但不结束”，只能 Ctrl+C。
        first.setDaemon(true);
        second.setDaemon(true);
        first.start();
        second.start();

        sleepQuietly(400); // 给两条线程足够时间互相卡住
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        long[] deadlockedIds = bean.findDeadlockedThreads();
        if (deadlockedIds == null) {
            System.out.println("  这次没有检测到死锁（时序没撞上），多跑几次；生产环境用 jstack <pid> 抓栈");
        } else {
            ThreadInfo[] infos = bean.getThreadInfo(deadlockedIds);
            System.out.println("  检测到 " + infos.length + " 条死锁线程：");
            for (ThreadInfo info : infos) {
                System.out.println("    线程 " + info.getThreadName()
                        + " 正在等待锁 " + info.getLockName()
                        + "，该锁被 " + info.getLockOwnerName() + " 持有");
                StackTraceElement[] stack = info.getStackTrace();
                for (int i = 0; i < Math.min(3, stack.length); i++) {
                    System.out.println("      at " + stack[i]);
                }
            }
            System.out.println("  结论：两条线程各自持有对方想要的锁，形成等待环路，谁也不会主动释放。");
        }
        System.out.println("  真实排查套路：jps 找 pid -> jstack pid | grep -A 20 \"Found one Java-level deadlock\"");
    }

    // ------------------------------------------------------------------
    // 2. 修复一：固定加锁顺序（不会形成环路）
    // ------------------------------------------------------------------
    private static void fixByOrdering() {
        System.out.println("-- 2. 修复一：所有线程按同一个全局顺序加锁，等待关系不可能成环 --");
        Object accountA = new Object();
        Object accountB = new Object();

        Thread thread1 = new Thread(() -> transferInOrder("ordered-1", accountA, accountB), "ordered-1");
        Thread thread2 = new Thread(() -> transferInOrder("ordered-2", accountA, accountB), "ordered-2");
        // 注意：两条线程传入的参数顺序可以不同，acquireInOrder 会自己排成全局一致的顺序
        Thread thread3 = new Thread(() -> transferInOrder("ordered-3", accountB, accountA), "ordered-3");
        thread1.start();
        thread2.start();
        thread3.start();
        joinQuietly(thread1, 3000);
        joinQuietly(thread2, 3000);
        joinQuietly(thread3, 3000);
        System.out.println("  三条线程全部完成，没有死锁");
    }

    /**
     * 先按 System.identityHashCode 排出一个全局顺序，再依次加锁。
     * 换成业务对象时通常用“账户 ID 大小”排序（例如 min(fromId, toId) 先加锁），道理相同。
     */
    private static void transferInOrder(String name, Object one, Object other) {
        Object first;
        Object second;
        if (System.identityHashCode(one) <= System.identityHashCode(other)) {
            first = one;
            second = other;
        } else {
            first = other;
            second = one;
        }
        synchronized (first) {
            sleepQuietly(50); // 模拟转账耗时，放大竞争窗口
            synchronized (second) {
                System.out.println("  [" + name + "] 按固定顺序拿到两把锁，转账完成");
            }
        }
    }

    // ------------------------------------------------------------------
    // 3. 修复二：减少锁粒度（不嵌套持有多把锁）
    // ------------------------------------------------------------------
    private static void fixBySmallerLock() {
        System.out.println("-- 3. 修复二：把“同时持有两把锁”拆成“两次独立的原子操作” --");
        AtomicInteger balanceA = new AtomicInteger(100);
        AtomicInteger balanceB = new AtomicInteger(100);

        Thread[] threads = new Thread[10];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = new Thread(() -> {
                // 每一步都是单字段原子的，不存在“持有 A 等 B”的嵌套，天然不可能死锁
                balanceA.addAndGet(-10);
                balanceB.addAndGet(10);
            }, "transfer-" + (i + 1));
        }
        for (Thread thread : threads) {
            thread.start();
        }
        for (Thread thread : threads) {
            joinQuietly(thread, 3000);
        }
        System.out.println("  10 次转账后：A = " + balanceA.get() + "，B = " + balanceB.get()
                + "（A 应为 0，B 应为 200）");
        System.out.println("  代价：两个字段不再是一个整体，需要“跨字段强一致”时仍要靠单锁或数据库事务。");
    }

    // ------------------------------------------------------------------
    // 4. 修复三：tryLock 带超时，拿不到就放弃重试
    // ------------------------------------------------------------------
    private static void fixByTryLock() {
        System.out.println("-- 4. 修复三：tryLock(timeout) 拿不到就放弃，避免无限等待 --");
        ReentrantLock lockA = new ReentrantLock();
        ReentrantLock lockB = new ReentrantLock();

        Thread thread1 = new Thread(() -> tryLockTransfer("trylock-1", lockA, lockB), "trylock-1");
        Thread thread2 = new Thread(() -> tryLockTransfer("trylock-2", lockB, lockA), "trylock-2");
        thread1.start();
        thread2.start();
        joinQuietly(thread1, 3000);
        joinQuietly(thread2, 3000);
        System.out.println("  两条线程都结束了：最多只有一个成功，另一个失败后释放锁退出（真实系统里应记录并重试）");
    }

    private static void tryLockTransfer(String name, ReentrantLock first, ReentrantLock second) {
        boolean gotFirst = false;
        boolean gotSecond = false;
        try {
            gotFirst = first.tryLock(200, TimeUnit.MILLISECONDS);
            if (!gotFirst) {
                System.out.println("  [" + name + "] 200ms 内没拿到第一把锁，直接放弃，不会死等");
                return;
            }
            sleepQuietly(50);
            gotSecond = second.tryLock(200, TimeUnit.MILLISECONDS);
            if (!gotSecond) {
                System.out.println("  [" + name + "] 没拿到第二把锁，回滚并释放第一把锁");
                return;
            }
            System.out.println("  [" + name + "] 两把锁都拿到，转账完成");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            // 顺序与加锁顺序相反，并且必须判断是否真的拿到了锁，否则会 IllegalMonitorStateException
            if (gotSecond) {
                second.unlock();
            }
            if (gotFirst) {
                first.unlock();
            }
        }
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------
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
