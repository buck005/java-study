package com.javastudy.stage04.basic;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 【本节目标】
 * 1. 会用三种方式创建线程：继承 Thread、实现 Runnable、Callable + FutureTask。
 * 2. 能说出 NEW / RUNNABLE / BLOCKED / WAITING / TIMED_WAITING / TERMINATED 分别在什么场景出现，
 *    并且在控制台上亲眼看到它们。
 * 3. 理解 join（等另一个线程结束）与 interrupt（协作式中断）的正确用法。
 * 4. 分清 Thread.sleep 与 Object.wait 的差别。
 *
 * 【阅读顺序】
 * createByExtendingThread() -> createByRunnable() -> createByCallable()
 * -> lifecycle() -> joinDemo() -> interruptDemo() -> sleepVsWait()
 *
 * 【观察点】
 * - 每条打印都带上线程名，确认代码到底跑在哪条线程上。Java 里“当前线程”是一等概念，
 *   不像 JS 只有唯一一条主线程。
 * - lifecycle() 中同一个 Thread 对象在不同时刻 getState() 的返回值。
 * - interruptDemo() 中 InterruptedException 抛出后中断标志会被 JVM 清掉，必须自己恢复。
 *
 * 与前端的心智差异：
 * JS 是“单线程 + 事件循环”，setTimeout / Promise 只是把回调排进队列，永远不会出现两段代码真正同时执行；
 * Java 是“多线程 + 阻塞模型”，new Thread().start() 之后确实有两条执行流同时在推进。
 * 因此必须自己处理可见性、原子性、死锁——这就是本阶段是本路线最难一段的原因。
 */
public final class ThreadBasicsDemo {

    private ThreadBasicsDemo() {
    }

    public static void run() {
        System.out.println("[basic] 当前线程 = " + Thread.currentThread().getName()
                + "，JVM 可用处理器 = " + Runtime.getRuntime().availableProcessors());
        createByExtendingThread();
        createByRunnable();
        createByCallable();
        lifecycle();
        joinDemo();
        interruptDemo();
        sleepVsWait();
    }

    // ------------------------------------------------------------------
    // 方式一：继承 Thread 并重写 run()
    // ------------------------------------------------------------------
    private static void createByExtendingThread() {
        System.out.println("-- 方式一：继承 Thread，重写 run() --");
        Thread thread = new CounterThread("counter-thread");
        thread.start(); // start() 才会真正创建操作系统线程并回调 run()；直接调用 run() 只是普通方法调用
        joinQuietly(thread, 2000);
        System.out.println("  主线程在 join 之后继续执行");
    }

    /**
     * 继承 Thread 的代价：Java 是单继承，这个类就不能再继承别的类了，
     * 所以真实项目里几乎都用 Runnable / Callable（它们只是“任务”，与线程解耦）。
     */
    private static final class CounterThread extends Thread {

        CounterThread(String name) {
            super(name); // 线程名一定要给，否则排查日志时只能看到 thread-0、thread-1
        }

        @Override
        public void run() {
            int sum = 0;
            for (int i = 1; i <= 100; i++) {
                sum += i;
            }
            System.out.println("  [" + getName() + "] 继承 Thread 方式执行完毕，sum = " + sum);
        }
    }

    // ------------------------------------------------------------------
    // 方式二：实现 Runnable，把任务交给 Thread
    // ------------------------------------------------------------------
    private static void createByRunnable() {
        System.out.println("-- 方式二：实现 Runnable（推荐，任务与线程解耦）--");
        Runnable task = () -> System.out.println("  [worker-1] Runnable 执行，线程名 = "
                + Thread.currentThread().getName());
        Thread thread = new Thread(task, "worker-1");
        thread.start();
        joinQuietly(thread, 2000);
    }

    // ------------------------------------------------------------------
    // 方式三：Callable + FutureTask，能拿到返回值，也能抛受检异常
    // ------------------------------------------------------------------
    private static void createByCallable() {
        System.out.println("-- 方式三：Callable + FutureTask，可以拿到返回值 --");
        Callable<Integer> task = () -> {
            int sum = 0;
            for (int i = 1; i <= 100; i++) {
                sum += i;
            }
            return sum;
        };
        FutureTask<Integer> futureTask = new FutureTask<>(task);
        Thread thread = new Thread(futureTask, "calc-thread");
        thread.start();
        try {
            // 一定要带超时：如果任务卡死，get() 会永远阻塞，等于把主线程也拖死。
            // 这一点和 JS 的 await 完全不同：await 只会挂起当前协程，这里阻塞的是整条线程。
            int result = futureTask.get(2, TimeUnit.SECONDS);
            System.out.println("  [calc-thread] 1+2+...+100 = " + result);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            System.out.println("  任务内部抛出了异常：" + e.getCause());
        } catch (TimeoutException e) {
            System.out.println("  等待超时，取消任务");
            futureTask.cancel(true); // true 表示尝试中断正在执行的任务
        }
        joinQuietly(thread, 2000);
    }

    // ------------------------------------------------------------------
    // 线程生命周期
    // ------------------------------------------------------------------
    private static void lifecycle() {
        System.out.println("-- 线程生命周期：NEW -> RUNNABLE -> (BLOCKED / WAITING / TIMED_WAITING) -> TERMINATED --");
        Object monitor = new Object();
        CountDownLatch holderInside = new CountDownLatch(1);

        Thread holder = new Thread(() -> {
            synchronized (monitor) {
                holderInside.countDown();
                sleepQuietly(500); // 持锁睡觉：这段时间里别的线程抢锁会进入 BLOCKED
            }
        }, "holder");

        System.out.println("  1) start() 之前：" + holder.getState() + "（NEW）");
        holder.start();
        awaitQuietly(holderInside, 1000);

        Thread blocked = new Thread(() -> {
            synchronized (monitor) {
                // 只是抢一把锁，拿到后立刻退出
                System.out.println("  [blocked] 终于拿到锁（说明 holder 已经释放）");
            }
        }, "blocked");
        blocked.start();
        sleepQuietly(120);

        System.out.println("  2) holder 正在 sleep(500)：" + holder.getState() + "（TIMED_WAITING）");
        System.out.println("  3) blocked 抢不到 monitor：" + blocked.getState() + "（BLOCKED，锁竞争失败）");

        CountDownLatch release = new CountDownLatch(1);
        Thread waiting = new Thread(() -> {
            try {
                release.await(); // 无超时的 await -> WAITING；有超时的 await(1, SECONDS) -> TIMED_WAITING
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "waiting");
        waiting.start();
        sleepQuietly(120);
        System.out.println("  4) waiting 卡在无超时 await()：" + waiting.getState() + "（WAITING）");
        release.countDown();

        joinQuietly(holder, 3000);
        joinQuietly(blocked, 3000);
        joinQuietly(waiting, 3000);
        System.out.println("  5) 全部结束：holder=" + holder.getState()
                + "，blocked=" + blocked.getState()
                + "，waiting=" + waiting.getState() + "（TERMINATED）");
        System.out.println("  注意：RUNNABLE 同时包含“正在运行”和“就绪、等 CPU 时间片”两种，所以不存在 RUNNING 状态。");
    }

    // ------------------------------------------------------------------
    // join：主线程等子线程算完再汇总
    // ------------------------------------------------------------------
    private static void joinDemo() {
        System.out.println("-- join：等待另一个线程结束 --");
        long[] parts = new long[2]; // 数组在 lambda 里可以修改元素，因为引用本身是 effectively final
        Thread sum1 = new Thread(() -> parts[0] = sum(1, 500_000), "sum-1");
        Thread sum2 = new Thread(() -> parts[1] = sum(500_001, 1_000_000), "sum-2");
        sum1.start();
        sum2.start();
        joinQuietly(sum1, 2000);
        joinQuietly(sum2, 2000);
        System.out.println("  两个子线程都结束后汇总：总和 = " + (parts[0] + parts[1])
                + "（如果不 join，这里可能读到 0）");
    }

    // ------------------------------------------------------------------
    // interrupt：协作式中断
    // ------------------------------------------------------------------
    private static void interruptDemo() {
        System.out.println("-- interrupt：只是设置一个标志位，是否退出由被中断线程决定 --");
        Thread worker = new Thread(() -> {
            int rounds = 0;
            while (!Thread.currentThread().isInterrupted() && rounds < 10_000) {
                rounds++;
                try {
                    Thread.sleep(20); // sleep / wait / join 这些阻塞方法会对中断做出响应
                } catch (InterruptedException e) {
                    System.out.println("  [interrupt-worker] 捕获 InterruptedException，此时 isInterrupted = "
                            + Thread.currentThread().isInterrupted() + "（JVM 已把标志清掉）");
                    Thread.currentThread().interrupt(); // 恢复中断标志，让外层逻辑还能感知到“被要求停止”
                    System.out.println("  [interrupt-worker] 恢复之后 isInterrupted = "
                            + Thread.currentThread().isInterrupted());
                }
            }
            System.out.println("  [interrupt-worker] 循环退出，rounds = " + rounds);
        }, "interrupt-worker");

        worker.start();
        sleepQuietly(100);
        System.out.println("  [main] 调用 worker.interrupt()");
        worker.interrupt();
        joinQuietly(worker, 3000);
        System.out.println("  坑：不恢复中断标志，会导致外层（如线程池、Netty 的 IO 线程）以为没发生过中断。");
    }

    // ------------------------------------------------------------------
    // sleep vs wait
    // ------------------------------------------------------------------
    private static void sleepVsWait() {
        System.out.println("-- sleep 与 wait 的区别 --");
        System.out.println("  Thread.sleep(ms)：Thread 的静态方法，不释放已持有的锁，只让出 CPU，");
        System.out.println("                    到点自动醒（TIMED_WAITING）；JS 里没有对应物，setTimeout 不阻塞任何线程。");
        System.out.println("  obj.wait()：Object 的方法，必须在 synchronized 块内调用，会释放对象锁，");
        System.out.println("              需要别人 notify/notifyAll 或超时才会醒（WAITING / TIMED_WAITING）。");

        Object notLocked = new Object();
        try {
            notLocked.wait(10); // 没有持有该对象的 monitor，直接调用必然抛异常
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IllegalMonitorStateException e) {
            System.out.println("  在 synchronized 之外调用 wait() -> IllegalMonitorStateException（新手高频错误）");
        }

        // 正常的 wait / notify 配合：注意一定要用 while 循环判断条件，防止虚假唤醒
        Object monitor = new Object();
        boolean[] ready = {false};
        Thread notifier = new Thread(() -> {
            sleepQuietly(100);
            synchronized (monitor) {
                ready[0] = true;
                monitor.notifyAll();
                System.out.println("  [notifier] 修改共享变量后 notifyAll");
            }
        }, "notifier");

        notifier.start();
        long deadline = System.currentTimeMillis() + 2000;
        synchronized (monitor) {
            while (!ready[0]) {
                long remain = deadline - System.currentTimeMillis();
                if (remain <= 0) {
                    break; // 兜底：即使没等到通知也能退出，绝不允许无限等待
                }
                try {
                    monitor.wait(remain);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        System.out.println("  [main] 被唤醒，ready = " + ready[0]);
        joinQuietly(notifier, 2000);
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------
    private static long sum(int from, int to) {
        long total = 0;
        for (int i = from; i <= to; i++) {
            total += i;
        }
        return total;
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

    private static void awaitQuietly(CountDownLatch latch, long millis) {
        try {
            latch.await(millis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
