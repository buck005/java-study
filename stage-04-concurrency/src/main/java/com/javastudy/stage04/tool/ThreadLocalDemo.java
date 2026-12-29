package com.javastudy.stage04.tool;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 【本节目标】
 * 1. 理解 ThreadLocal 是“每条线程一份独立副本”，不是“共享变量”。
 * 2. 亲手复现“线程池复用线程 + 不 remove”导致的脏数据 bug。
 * 3. 说清 ThreadLocal 为什么会内存泄漏（ThreadLocalMap 的 key 是弱引用，value 是强引用）。
 * 4. 知道 InheritableThreadLocal 的用途与局限。
 *
 * 【阅读顺序】
 * isolatedCopy() -> dirtyDataBug() -> whyLeak() -> inheritable()
 *
 * 【观察点】
 * - isolatedCopy 里三条线程打印出三个不同的值，互不影响。
 * - dirtyDataBug 里第二条任务读到的是上一条任务留下的 "user-A"：线程池里的线程是复用的，
 *   ThreadLocal 的值挂在线程对象上，线程不销毁，值就不会消失。
 * - inheritable 只有“创建子线程那一刻”才会复制父线程的值；线程池里的线程早就创建好了，所以复制不到。
 *
 * 与前端的心智差异：
 * 前端用 AsyncLocalStorage / 闭包 + 参数传递来携带“请求上下文”；
 * Java 里 ThreadLocal 就是那个“隐式的、按线程隔离的上下文”，
 * Spring 的 RequestContextHolder、MyBatis 的 SqlSession、日志 MDC 全都靠它。
 * 但也正因为是隐式的，忘了 remove 就会串数据——这是线上事故的常见来源。
 */
public final class ThreadLocalDemo {

    /** 模拟“当前登录用户”这个请求级上下文。 */
    private static final ThreadLocal<String> CURRENT_USER = new ThreadLocal<>();

    private ThreadLocalDemo() {
    }

    public static void run() {
        isolatedCopy();
        dirtyDataBug();
        whyLeak();
        inheritable();
    }

    // ------------------------------------------------------------------
    // 1. 每个线程一份副本
    // ------------------------------------------------------------------
    private static void isolatedCopy() {
        System.out.println("-- 1. 每个线程一份独立副本 --");
        Thread[] threads = new Thread[3];
        for (int i = 0; i < threads.length; i++) {
            final String user = "user-" + (i + 1);
            threads[i] = new Thread(() -> {
                CURRENT_USER.set(user);
                sleepQuietly(10); // 故意让线程交错执行
                System.out.println("  [" + Thread.currentThread().getName() + "] 读到 " + CURRENT_USER.get());
                CURRENT_USER.remove(); // 用完就删，是好习惯
            }, "tl-worker-" + (i + 1));
        }
        for (Thread thread : threads) {
            thread.start();
        }
        for (Thread thread : threads) {
            joinQuietly(thread, 2000);
        }
        System.out.println("  主线程里 CURRENT_USER.get() = " + CURRENT_USER.get() + "（是 null，互不干扰）");
    }

    // ------------------------------------------------------------------
    // 2. 线程池中不 remove 的经典 bug
    // ------------------------------------------------------------------
    private static void dirtyDataBug() {
        System.out.println("-- 2. 线程池复用一个线程 + 不 remove → 脏数据 --");
        // 只留 1 条线程，保证三个任务一定跑在同一条线程上，现象稳定可复现
        ExecutorService pool = new ThreadPoolExecutor(
                1, 1, 0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(),
                r -> new Thread(r, "single-thread-pool"));

        pool.execute(() -> {
            CURRENT_USER.set("user-A");
            System.out.println("  [任务1] 设置 user-A，get = " + CURRENT_USER.get());
            // 忘记 remove()：值会一直挂在池中这条线程的 ThreadLocalMap 上
        });
        pool.execute(() -> {
            String leaked = CURRENT_USER.get();
            System.out.println("  [任务2] 没有 set 直接 get = " + leaked + " ← 上一任务泄漏的值（脏数据）");
            CURRENT_USER.remove(); // 正确的收尾
        });
        pool.execute(() -> {
            String afterRemove = CURRENT_USER.get();
            System.out.println("  [任务3] remove 之后 get = " + afterRemove + "（终于干净了）");
        });

        pool.shutdown();
        awaitQuietly(pool, 3, TimeUnit.SECONDS);
        System.out.println("  正确写法：try { set(x); 业务 } finally { remove(); }");
    }

    // ------------------------------------------------------------------
    // 3. 内存泄漏原理
    // ------------------------------------------------------------------
    private static void whyLeak() {
        System.out.println("-- 3. ThreadLocal 内存泄漏原理 --");
        System.out.println("  结构：Thread -> ThreadLocalMap（每个线程一个） -> Entry[]");
        System.out.println("  Entry 的 key 是 ThreadLocal 的【弱引用】，value 是【强引用】。");
        System.out.println("  当业务代码把 ThreadLocal 变量置为 null（例如方法结束、类卸载），");
        System.out.println("  key 会被 GC 回收变成 null，但 value 仍被 Entry 强引用，而 Entry 又被线程强引用；");
        System.out.println("  线程如果是线程池里的常驻线程，就会一直活着 → value 永远回收不掉 → 内存泄漏。");
        System.out.println("  JDK 的兜底：get/set/remove 时会顺带清理 key == null 的 Entry，但只有被访问到才清。");
        System.out.println("  结论：只要用了线程池，就必须在 finally 里 remove()。");
    }

    // ------------------------------------------------------------------
    // 4. InheritableThreadLocal
    // ------------------------------------------------------------------
    private static void inheritable() {
        System.out.println("-- 4. InheritableThreadLocal：子线程创建时复制父线程的值 --");
        InheritableThreadLocal<String> traceId = new InheritableThreadLocal<>();
        traceId.set("trace-abc");
        Thread child = new Thread(() -> System.out.println("  子线程读到 traceId = " + traceId.get()),
                "child-thread");
        child.start();
        joinQuietly(child, 2000);
        System.out.println("  局限：只在 new Thread() 那一刻复制；线程池的线程是提前创建好的，复制不到。");
        System.out.println("  现代替代：阿里 TransmittableThreadLocal（TTL）或显式把上下文作为参数传递。");
        System.out.println("  虚拟线程同样是 Thread，规则不变：创建时机才是决定能否继承的关键。");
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
