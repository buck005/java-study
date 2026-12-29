package com.javastudy.stage08.async;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * 异步任务示例：把耗时操作从请求线程里挪走。
 *
 * 【本节目标】
 * 1. 掌握 @Async 的用法与两个前提条件（@EnableAsync + 通过代理调用）。
 * 2. 理解 Spring 默认线程池的问题，以及为什么要自定义 ThreadPoolTaskExecutor。
 * 3. 认识 CompletableFuture 作为异步结果载体。
 *
 * 【阅读顺序】
 * 类注解 -> sendWelcomeEmail（无返回值）-> computeAsync（有返回值）-> 类尾的线程池说明。
 *
 * 【观察点】
 * - ★ @Async 生效的两个必要条件：
 *   (1) 启动类（或配置类）上有 @EnableAsync，否则注解被静默忽略；
 *   (2) 调用必须经过 Spring 代理 —— 也就是"别的 Bean 调它"。
 *       本类被 UserEventListener 调用，满足条件；如果在本类内部 this.sendWelcomeEmail() 调用，就不会异步。
 * - ★ @Async 方法必须是 public：代理拦不到 private/protected 方法。
 * - ★ 无返回值用 void，有返回值用 CompletableFuture<T>（不要用 Future<T>，Spring 5 起已不推荐）。
 *   想拿到结果就 cf.get() / cf.join() / thenApply，注意 join 会阻塞调用线程，别在请求线程里等太久。
 * - ★ 异常处理：void 方法抛出的异常会被 AsyncUncaughtExceptionHandler 接住并打日志（默认只打一行，容易漏看）；
 *   CompletableFuture 的异常会被封装进 future，不 get() 就永远看不到 —— 建议显式 whenComplete 记录。
 * - 前端对照：相当于把"发邮件"塞进 Promise.then 里，不阻塞主流程；
 *   区别是 Java 的异步要靠线程池，而 Node 是单线程事件循环。
 */
@Service
public class AsyncTaskService {

    private static final Logger log = LoggerFactory.getLogger(AsyncTaskService.class);

    /**
     * 模拟发送欢迎邮件。
     * <p>
     * void 返回值：调用方不关心结果，异步执行后立刻返回。
     * 方法体里用 sleep 模拟网络耗时（真实项目是调用邮件服务/发 MQ）。
     */
    @Async
    public void sendWelcomeEmail(Long userId, String name, String email) {
        log.info("[异步] 线程 {} 开始为 userId={} 发送欢迎邮件", Thread.currentThread().getName(), userId);
        try {
            Thread.sleep(300L); // 模拟 SMTP 或第三方 API 的耗时
        } catch (InterruptedException e) {
            // 恢复中断标记，让上层线程池/框架知道"这个线程被要求中断"
            Thread.currentThread().interrupt();
            log.warn("[异步] 发送欢迎邮件的线程被中断", e);
            return;
        }
        log.info("[异步] 线程 {} 已向 {} 发送欢迎邮件（{}，模拟成功）",
                Thread.currentThread().getName(), email, name);
    }

    /**
     * 有返回值的异步任务：调用方拿到 CompletableFuture 后可继续做别的事。
     * <p>
     * supplyAsync 才是"带返回值"的写法；CompletableFuture.completedFuture 用于已经算好的值。
     */
    @Async
    public CompletableFuture<String> computeAsync(int n) {
        log.info("[异步] 线程 {} 开始计算 n={}", Thread.currentThread().getName(), n);
        long sum = 0;
        for (int i = 1; i <= n; i++) {
            sum += i;
        }
        return CompletableFuture.completedFuture("1.." + n + " 的和是 " + sum);
    }

    /*
     * ==================================================================================
     * 【扩展阅读】为什么一定要自己定义线程池
     *
     * 1) 默认用的是哪个池？
     *    - Spring Boot 的 TaskExecutionAutoConfiguration 会提供一个名为 applicationTaskExecutor 的
     *      ThreadPoolTaskExecutor：核心线程 8、最大线程 Integer.MAX_VALUE、队列容量 Integer.MAX_VALUE。
     *      看着"够用"，实际隐患是两个无界参数：任务堆积时队列会一直涨（OOM），
     *      或者线程被无限创建（内存与上下文切换双爆），而且所有 @Async 任务挤在同一个池里互相抢资源。
     *    - 如果容器里连一个 TaskExecutor 都没有（纯 Spring、没引 Boot），@Async 会退化成
     *      SimpleAsyncTaskExecutor：每次调用都 new 一个线程，没有任何上限，最容易出事故。
     *    - 定时任务（@Scheduled）用的是另一套：ThreadPoolTaskScheduler，默认池大小 1，
     *      多个 @Scheduled 方法会互相排队（一个慢任务会拖住其它任务）。
     *
     * 2) 自定义线程池片段（放到 config/AsyncConfig.java 里即可生效，本工程为保持精简只写在这里）：
     *
     *    @Configuration
     *    public class AsyncConfig {
     *
     *        @Bean("mailExecutor")
     *        public ThreadPoolTaskExecutor mailExecutor() {
     *            ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
     *            executor.setCorePoolSize(4);            // 核心线程数，常驻
     *            executor.setMaxPoolSize(16);            // 峰值线程数
     *            executor.setQueueCapacity(200);         // 队列满了才扩到 maxPoolSize
     *            executor.setKeepAliveSeconds(60);       // 超出核心的线程空闲多久被回收
     *            executor.setThreadNamePrefix("mail-");  // 线程名，排障时一眼看出是谁
     *            executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
     *            executor.setWaitForTasksToCompleteOnShutdown(true); // 优雅停机，别把任务丢了
     *            executor.setAwaitTerminationSeconds(30);
     *            return executor;
     *        }
     *    }
     *
     *    然后在方法上指定：@Async("mailExecutor")，避免不同类型任务抢同一个池。
     *
     * 3) 线程池参数怎么算：IO 密集型（调接口、发邮件）线程数可以大一些，经验值 2N（N = CPU 核数）；
     *    计算密集型约等于 N 或 N+1。真实数值必须压测，别照搬。
     * ==================================================================================
     */
}
