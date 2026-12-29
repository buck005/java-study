package com.javastudy.stage08.schedule;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 定时任务示例：每 30 秒打印一次心跳。
 *
 * 【本节目标】
 * 1. 掌握 @Scheduled 的三种时间配置：fixedRate / fixedDelay / cron。
 * 2. 分清 fixedRate 与 fixedDelay 的差别（这是最常被混淆的一组）。
 * 3. 知道定时任务在生产环境要注意什么。
 *
 * 【阅读顺序】
 * 类注解 -> heartbeat -> 类尾的 cron 速查与生产注意事项。
 *
 * 【观察点】
 * - ★ 三个属性的区别：
 *   fixedRate  = 每隔 N 毫秒"开始"一次（按固定频率，不等上一次跑完）。任务耗时 > N 时会并发/排队执行。
 *   fixedDelay = 上一次"结束后"再等 N 毫秒开始下一次（串行，间隔稳定，推荐用于有状态任务）。
 *   cron       = 按日历表达式触发，如 "0 0 2 * * ?" 表示每天凌晨 2 点。
 * - ★ @Scheduled 的三个前提：
 *   (1) 启动类有 @EnableScheduling；
 *   (2) 方法是 void 且无参数（有参数会启动报错）；
 *   (3) 所在类是 Spring Bean。
 * - ★ 默认单线程：Spring 默认的 TaskScheduler 只有一个线程，所有 @Scheduled 方法共用。
 *   一个慢任务会阻塞其它任务，还会让 fixedRate 的"频率"彻底失真。
 *   解法：配置 spring.task.scheduling.pool.size=5，或自定义 ThreadPoolTaskScheduler Bean。
 * - ★ 框架只有一个实例时没问题，但一旦部署多台机器（集群），每个实例都会执行一遍 ——
 *   这就是"重复执行"事故。解法：分布式锁（Redis / 数据库）、或上 XXL-JOB / ElasticJob 这类调度平台。
 * - ★ 定时任务里绝不能直接把异常抛出去（会中断后续触发），必须自己 try-catch 并记录。
 *   本方法只是打印日志，风险低；真实任务（对账、清理）必须包 try-catch。
 * - 本类的计数器用 AtomicLong：虽然当前是单线程调度，但未来加了多线程调度也不会算错。
 */
@Component
public class ScheduledTasks {

    private static final Logger log = LoggerFactory.getLogger(ScheduledTasks.class);

    /** 心跳次数，仅用于演示"任务在重复执行" */
    private final AtomicLong heartbeatCount = new AtomicLong(0);

    /**
     * 心跳任务：应用启动 10 秒后开始，之后每 30 秒执行一次（按开始时间计算）。
     * <p>
     * initialDelay 用来错开启动瞬间的忙碌期（此时容器还在预热、连接池还没建满）。
     */
    @Scheduled(fixedRate = 30_000, initialDelay = 10_000)
    public void heartbeat() {
        long count = heartbeatCount.incrementAndGet();
        // 用 info 级别：学习者需要在控制台直接看到它
        log.info("[定时任务] 第 {} 次心跳, 当前时间={}", count, LocalDateTime.now());
    }

    /*
     * ==================================================================================
     * 【扩展阅读】cron 表达式速查（Spring 的 cron 是 6 位，秒在最前；Linux crontab 是 5 位，没有秒）
     *
     *   秒 分 时 日 月 周
     *   0 0 2 * * ?     每天 02:00:00（日和周必须有一个是 ?，表示"不指定"）
     *   0/30 * * * * ?  每 30 秒（等价于 fixedRate = 30000）
     *   0 0/5 * * * ?   每 5 分钟整点
     *   0 0 9 * * MON-FRI  周一到周五 09:00
     *   0 0 0 1 * ?     每月 1 号 0 点
     *
     * 记忆法：* 任意值；? 不指定（只能用在日/周）；/ 步长；- 区间；, 枚举；L 最后一天；W 最近工作日。
     *
     * 【生产注意事项】
     * 1. 多实例会重复执行 -> 分布式锁或调度平台（本工程只有一个实例，看不出来）。
     * 2. 任务要幂等：失败重试、手动补跑时不能产生重复数据。
     * 3. 长任务要设超时 + 可中断，否则会一直占着线程。
     * 4. 不要放重业务逻辑：定时任务只做"触发"，业务扔给异步线程池或 MQ。
     * 5. 打点监控：开始/结束/耗时/异常都要有日志，否则线上无感失败。
     * 6. 时区：Spring 的 cron 默认用服务器时区（可用 zone 属性指定，如 zone = "Asia/Shanghai"）。
     * ==================================================================================
     */
}
