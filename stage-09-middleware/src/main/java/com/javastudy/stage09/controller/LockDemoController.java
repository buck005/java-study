package com.javastudy.stage09.controller;

import com.javastudy.stage09.common.BizException;
import com.javastudy.stage09.common.Result;
import com.javastudy.stage09.lock.RedisLockService;
import com.javastudy.stage09.service.StockService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 分布式锁演示：并发扣库存。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>把「加锁 → 执行临界区 → 解锁（finally）」这个模板写对，特别是 finally 不能漏。</li>
 *   <li>用并发请求验证：库存 10，20 个并发请求只有 10 个成功，其余返回「库存不足」。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code lock/RedisLockService}（tryLock / unlock）→ 2. {@code service/StockService}</li>
 *   <li>→ 3. 本类 → 4. 用 README 里的并发 curl 命令观察结果</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>锁的 TTL 是 10 秒：临界区（一次扣减）远小于它，所以不会出现「锁过期了业务还没跑完」。</li>
 *   <li>解锁写在 {@code finally} 里且传入自己的 value：即使业务抛异常也能释放，且不会误删别人的锁。</li>
 *   <li>没启动 Redis 时返回 503 + 引导文案（而不是 500）：
 *       拿不到锁就绝不进临界区，宁可失败也不能超卖。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/lock")
public class LockDemoController {

    /** 锁的 key。命名建议「业务:资源」，便于在 redis-cli 里 KEYS lock:* 一眼看出是谁的锁 */
    private static final String STOCK_LOCK_KEY = "lock:stock";

    /** 锁自动过期时间，防止客户端崩溃导致死锁；要大于临界区最长执行时间 */
    private static final Duration LOCK_TTL = Duration.ofSeconds(10);

    /** 抢锁的最长等待时间：并发场景下多等 500ms 换取更高的成功率 */
    private static final Duration LOCK_MAX_WAIT = Duration.ofMillis(500);

    private final RedisLockService lockService;
    private final StockService stockService;

    public LockDemoController(RedisLockService lockService, StockService stockService) {
        this.lockService = lockService;
        this.stockService = stockService;
    }

    /**
     * 扣减 1 个库存。
     *
     * <p>{@code POST /api/lock/stock/decrement}
     * <p>成功返回剩余库存；并发抢锁失败返回 429；库存为 0 返回 400；Redis 不可用返回 503。
     */
    @PostMapping("/stock/decrement")
    public Result<Map<String, Object>> decrementStock() {
        // 1) 先抢锁（最多等 500ms）。依然拿不到就快速失败，让调用方决定是否重试
        String lockValue = lockService.tryLock(STOCK_LOCK_KEY, LOCK_TTL, LOCK_MAX_WAIT);
        if (lockValue == null) {
            // 429 语义就是「请求太多，稍后重试」，比 500 更准确（前端/网关能据此退避）
            throw new BizException(429, "当前抢锁的请求太多，请稍后重试");
        }

        try {
            // 2) 临界区：同一时刻只有一个线程能进到这里，所以「读库存 → 判断 → 扣减」是串行的
            int remaining = stockService.decreaseOne();

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("remaining", remaining);
            data.put("stockBefore", remaining + 1);
            data.put("lockKey", STOCK_LOCK_KEY);
            return Result.ok(data);
        } finally {
            // 3) 释放锁必须放在 finally：业务抛异常（比如库存不足）也要解开，否则后面的请求全被卡住
            lockService.unlock(STOCK_LOCK_KEY, lockValue);
        }
    }

    /**
     * 查看当前库存，方便验证「只成功 10 次」。
     *
     * <p>{@code GET /api/lock/stock}
     */
    @GetMapping("/stock")
    public Result<Map<String, Object>> currentStock() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("stock", stockService.getStock());
        data.put("lockKey", STOCK_LOCK_KEY);
        return Result.ok(data);
    }
}
