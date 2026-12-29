package com.javastudy.stage04.future;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 【本节目标】
 * 1. 会用 supplyAsync（有返回值）/ runAsync（无返回值）把任务丢到自定义线程池。
 * 2. 分清 thenApply（转换结果）/ thenCompose（串行依赖）/ thenCombine（并行合并）。
 * 3. 会用 exceptionally / handle 处理异常，用 allOf / anyOf 做多任务编排。
 * 4. 知道 orTimeout 是 JDK 9+ 的超时控制手段（避免请求永远挂着）。
 * 5. 养成“不用公共 ForkJoinPool”的习惯：自己传 Executor。
 *
 * 【阅读顺序】
 * supplyAndRun() -> thenApplyAndCompose() -> thenCombine() -> exceptionHandling()
 * -> allOfAndAnyOf() -> timeout()
 *
 * 【观察点】
 * - thenApply / thenCompose 的回调默认可能跑在“上一个任务的线程”上，不一定是调用方线程。
 * - allOf 的总耗时约等于最慢那个任务（并行），而不是三者之和。
 * - anyOf 拿到的是最先完成的结果，其余任务仍在后台跑，最后用 shutdownNow 收尾。
 * - orTimeout 之后 join 会抛 CompletionException，cause 是 TimeoutException。
 *
 * 与前端 Promise 的对照表（写在注释里，方便随时回看）：
 * | 前端                        | Java CompletableFuture                          | 说明 |
 * | --------------------------- | ----------------------------------------------- | ---- |
 * | new Promise((res, rej)=>..)  | new CompletableFuture<>() + complete()/completeExceptionally() | 手动控制完成 |
 * | Promise.resolve(v)          | CompletableFuture.completedFuture(v)            | 已完成的 future |
 * | Promise.reject(e)           | CompletableFuture.failedFuture(e)               | JDK 9+ |
 * | Promise.all([...])          | CompletableFuture.allOf(...)                    | allOf 只返回 Void，需要自己 join 取各个结果 |
 * | Promise.race([...])         | CompletableFuture.anyOf(...)                    | 先完成的那个 |
 * | then / await                | thenApply / thenCompose / join                  | join 不抛受检异常，get 抛 |
 * | catch                       | exceptionally / handle                          | handle 无论成功失败都会执行 |
 * | Promise.allSettled           | allOf + 每个 future 单独 handle                  | 没有直接对应 |
 * | 没有原生超时                 | orTimeout / completeOnTimeout（JDK 9+）          | 强烈建议每个外部调用都加 |
 *
 * 与前端的心智差异：
 * Promise 的回调永远在微任务队列里、由唯一的事件循环执行，所以不存在“回调在哪个线程跑”的问题；
 * CompletableFuture 的回调可能跑在任意线程（上一个阶段的线程、调用方线程、线程池线程），
 * 因此回调里如果操作共享变量，依然要考虑线程安全。
 */
public final class CompletableFutureDemo {

    private CompletableFutureDemo() {
    }

    public static void run() {
        ExecutorService pool = newPool();
        try {
            supplyAndRun(pool);
            thenApplyAndCompose(pool);
            thenCombine(pool);
            exceptionHandling(pool);
            allOfAndAnyOf(pool);
            timeout(pool);
        } finally {
            // 演示型代码统一收尾，避免残留线程影响后续 Demo
            pool.shutdownNow();
            try {
                pool.awaitTermination(3, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // ------------------------------------------------------------------
    // 1. supplyAsync / runAsync
    // ------------------------------------------------------------------
    private static void supplyAndRun(ExecutorService pool) {
        System.out.println("-- 1. supplyAsync 有返回值，runAsync 没有 --");
        CompletableFuture<String> supply = CompletableFuture.supplyAsync(
                () -> "supplyAsync 的结果（线程 " + Thread.currentThread().getName() + "）", pool);
        CompletableFuture<Void> run = CompletableFuture.runAsync(
                () -> System.out.println("  runAsync 执行，线程 = " + Thread.currentThread().getName()), pool);
        System.out.println("  " + supply.join());
        run.join();
        System.out.println("  坑：不传 Executor 时会用公共的 ForkJoinPool.commonPool()，");
        System.out.println("      它线程数有限且被全 JVM 共享，一旦有阻塞任务就会拖垮所有使用者。");
    }

    // ------------------------------------------------------------------
    // 2. thenApply（转换）与 thenCompose（串行依赖）
    // ------------------------------------------------------------------
    private static void thenApplyAndCompose(ExecutorService pool) {
        System.out.println("-- 2. thenApply 转换结果；thenCompose 串起两个异步步骤 --");
        Integer doubled = CompletableFuture.supplyAsync(() -> 21, pool)
                .thenApply(value -> value * 2) // 同步转换，相当于 Promise.then(v => v * 2)
                .join();
        System.out.println("  thenApply：21 -> " + doubled);

        String detail = CompletableFuture.supplyAsync(() -> queryUserId("张三"), pool)
                .thenCompose(userId -> CompletableFuture.supplyAsync(() -> queryUserDetail(userId), pool))
                .join();
        System.out.println("  thenCompose（先查 id 再查详情）：" + detail);
        System.out.println("  区别：thenApply 的返回值是普通值；如果返回的是 CompletableFuture 就用 thenCompose，");
        System.out.println("        否则会得到 CompletableFuture<CompletableFuture<T>>（相当于忘了 await）。");
    }

    // ------------------------------------------------------------------
    // 3. thenCombine：两个独立任务并行后合并
    // ------------------------------------------------------------------
    private static void thenCombine(ExecutorService pool) {
        System.out.println("-- 3. thenCombine：两个独立调用并行，再合并结果 --");
        long start = System.nanoTime();
        CompletableFuture<String> userFuture = CompletableFuture.supplyAsync(() -> slowCall("用户信息", 120), pool);
        CompletableFuture<String> orderFuture = CompletableFuture.supplyAsync(() -> slowCall("订单列表", 150), pool);
        String merged = userFuture
                .thenCombine(orderFuture, (user, order) -> user + " + " + order)
                .join();
        long cost = (System.nanoTime() - start) / 1_000_000;
        System.out.println("  合并结果：" + merged);
        System.out.println("  耗时 ≈ " + cost + "ms（串行需要 270ms，并行只需等最慢的那个）");
    }

    // ------------------------------------------------------------------
    // 4. 异常处理：exceptionally / handle
    // ------------------------------------------------------------------
    private static void exceptionHandling(ExecutorService pool) {
        System.out.println("-- 4. exceptionally 与 handle --");
        String recovered = CompletableFuture.<String>supplyAsync(() -> {
            throw new IllegalStateException("下游接口 500");
        }, pool).exceptionally(throwable -> "兜底值（异常：" + throwable.getCause().getMessage() + "）").join();
        System.out.println("  exceptionally 恢复：" + recovered);

        String handled = CompletableFuture.<String>supplyAsync(() -> "正常结果", pool)
                .handle((value, throwable) -> throwable == null ? "handle 成功分支：" + value : "handle 失败分支")
                .join();
        System.out.println("  handle：" + handled);
        System.out.println("  区别：exceptionally 只在异常时执行并返回同类型兜底值；");
        System.out.println("        handle 无论成功失败都执行，可以根据 throwable 是否为 null 分流（更接近 Promise.finally + catch）。");
    }

    // ------------------------------------------------------------------
    // 5. allOf / anyOf
    // ------------------------------------------------------------------
    private static void allOfAndAnyOf(ExecutorService pool) {
        System.out.println("-- 5. allOf 等多个，anyOf 等最快的一个 --");
        long start = System.nanoTime();
        CompletableFuture<String> first = CompletableFuture.supplyAsync(() -> slowCall("接口A", 100), pool);
        CompletableFuture<String> second = CompletableFuture.supplyAsync(() -> slowCall("接口B", 120), pool);
        CompletableFuture<String> third = CompletableFuture.supplyAsync(() -> slowCall("接口C", 80), pool);
        CompletableFuture.allOf(first, second, third).join(); // allOf 只保证都完成，返回值是 Void
        long allCost = (System.nanoTime() - start) / 1_000_000;
        System.out.println("  allOf 结果：" + first.join() + " / " + second.join() + " / " + third.join());
        System.out.println("  allOf 耗时 ≈ " + allCost + "ms");

        Object fastest = CompletableFuture.anyOf(
                CompletableFuture.supplyAsync(() -> slowCall("慢接口", 300), pool),
                CompletableFuture.supplyAsync(() -> slowCall("快接口", 50), pool)
        ).join();
        System.out.println("  anyOf 最先返回：" + fastest);
    }

    // ------------------------------------------------------------------
    // 6. 超时控制
    // ------------------------------------------------------------------
    private static void timeout(ExecutorService pool) {
        System.out.println("-- 6. orTimeout：给异步任务加超时上限 --");
        CompletableFuture<String> slow = CompletableFuture.supplyAsync(() -> {
            try {
                Thread.sleep(1000); // 模拟一个卡住的下游
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "任务被中断";
            }
            return "慢任务完成";
        }, pool);

        try {
            String result = slow.orTimeout(200, TimeUnit.MILLISECONDS).join();
            System.out.println("  结果：" + result);
        } catch (CompletionException e) {
            System.out.println("  200ms 超时，异常类型 = " + e.getCause().getClass().getSimpleName()
                    + "（" + TimeoutException.class.getSimpleName() + "）");
        }
        System.out.println("  实践：所有跨进程调用都要有超时（orTimeout / HttpClient 的 timeout / 连接池 timeout），");
        System.out.println("        否则一次慢调用就会把线程池耗尽，进而整个服务雪崩。");
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------
    private static ExecutorService newPool() {
        AtomicInteger sequence = new AtomicInteger(1);
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable, "cf-worker-" + sequence.getAndIncrement());
            thread.setDaemon(false);
            return thread;
        };
        return Executors.newFixedThreadPool(6, factory);
    }

    private static String slowCall(String name, long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return name + " 被中断";
        }
        return name + "(" + Thread.currentThread().getName() + ")";
    }

    private static String queryUserId(String name) {
        sleepQuietly(30);
        return "id-" + name.hashCode();
    }

    private static String queryUserDetail(String userId) {
        sleepQuietly(30);
        return "详情[" + userId + "]";
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
