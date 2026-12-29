package com.javastudy.stage09.lock;

import com.javastudy.stage09.common.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * 基于 Redis 的分布式锁（手写版，理解原理用；生产环境建议直接用 Redisson）。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>用 {@code SET key value NX PX ttl} 实现「只有一个客户端能拿到锁」。</li>
 *   <li>理解解锁为什么必须「先比对 value 再删除」，以及为什么必须用 Lua 脚本做原子操作。</li>
 *   <li>知道手写锁的局限（不可重入、无自动续期、无等待队列），从而理解 Redisson 存在的价值。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>本类 → 2. {@code controller/LockDemoController}（在锁的保护下扣库存）</li>
 *   <li>→ 3. {@code practice/MiddlewarePractice.md} 第 4 题（换成 Redisson 并写对比）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>{@code setIfAbsent} 就是 {@code SET NX}：key 不存在才设置成功，天然互斥。</li>
 *   <li>key 的 value 必须是「持有者标识」（这里用 UUID）。如果 value 随便写个 "1"，
 *       A 的锁过期后被 B 拿到，A 执行完去解锁就会把 B 的锁删掉 —— 业务直接乱套。</li>
 *   <li>「比对 + 删除」两步如果不是原子的（先 get 再 del），中间可能正好过期并被别人加锁，
 *       于是还是删错。Lua 脚本在 Redis 里单线程执行，天然原子，这是唯一可靠的做法。</li>
 *   <li>TTL 的意义：客户端崩溃时锁能自动释放，避免死锁。TTL 太短的代价是任务没跑完锁就没了。</li>
 *   <li>Redis 不可用时<b>抛 {@link BizException}(503)</b>，让接口明确告诉调用方「现在拿不到锁，
 *       稍后重试」，而不是在没有锁的情况下继续扣库存（那会超卖）。</li>
 * </ul>
 */
@Service
public class RedisLockService {

    private static final Logger log = LoggerFactory.getLogger(RedisLockService.class);

    /**
     * 解锁脚本：只有「当前 value 等于我持有的 value」时才删除，否则返回 0。
     *
     * <p>脚本参数约定：KEYS[1] = 锁的 key，ARGV[1] = 我持有的 value。
     * 返回值 1 表示确实删掉了我的锁，0 表示锁已经不归我了（过期或被人抢走）。
     */
    private static final String UNLOCK_SCRIPT = """
            if redis.call('get', KEYS[1]) == ARGV[1] then
                return redis.call('del', KEYS[1])
            else
                return 0
            end
            """;

    /** 把脚本封装成对象后，Spring Data Redis 会用 EVALSHA 复用（不用每次传脚本文本） */
    private final DefaultRedisScript<Long> unlockScript =
            new DefaultRedisScript<>(UNLOCK_SCRIPT, Long.class);

    private final StringRedisTemplate redisTemplate;

    public RedisLockService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 尝试加锁（不等待，拿不到立刻返回 null）。
     *
     * <p>等价 Redis 命令：{@code SET lock:xxx <uuid> NX PX 10000}
     *
     * @param key 锁名，用业务语义命名，如 {@code lock:stock}
     * @param ttl 锁的自动过期时间，防止客户端崩溃导致死锁
     * @return 锁的持有者标识（解锁时必须原样传回）；返回 null 表示锁被别人占着
     * @throws BizException 503：Redis 不可用，无法保证互斥，调用方应拒绝继续执行临界区代码
     */
    public String tryLock(String key, Duration ttl) {
        // value 一定要唯一：它是「这把锁是我加的」的凭证
        String value = UUID.randomUUID().toString();
        try {
            Boolean success = redisTemplate.opsForValue().setIfAbsent(key, value, ttl);
            if (Boolean.TRUE.equals(success)) {
                log.debug("加锁成功：key={}, value={}, ttl={}s", key, value, ttl.toSeconds());
                return value;
            }
            log.debug("加锁失败（已被占用）：key={}", key);
            return null;
        } catch (RedisConnectionFailureException e) {
            log.warn("Redis 不可用，分布式锁无法工作：key={}", key);
            throw new BizException(503, "Redis 不可用，分布式锁拿不到，为避免超卖本次操作已拒绝。"
                    + "请先启动 Redis：docker compose up -d");
        }
    }

    /**
     * 带等待的加锁：在 {@code maxWait} 时间内不断重试，拿不到才返回 null。
     *
     * <p>为什么要等待：如果只有「立刻失败」的 tryLock，20 个并发请求里会有一大半直接回 429，
     * 演示结果就变成长短不一的混合响应，看不出「库存只减 10 次」。业务上大多数场景也愿意
     * 多等几百毫秒换取成功率。
     *
     * <p>注意这里是<b>轮询</b>实现（每 20ms 试一次），会白白消耗 Redis 的 QPS。
     * Redisson 的做法是「订阅解锁消息 + 等待通知」（{@code tryLock(waitTime, leaseTime, unit)}），
     * 这也是生产环境建议直接用 Redisson 的原因之一（见练习任务 4）。
     *
     * @param key     锁名
     * @param ttl     锁的自动过期时间
     * @param maxWait 最长等待时间
     * @return 持有者标识；超时仍未拿到返回 null
     */
    public String tryLock(String key, Duration ttl, Duration maxWait) {
        long deadline = System.nanoTime() + maxWait.toNanos();
        while (true) {
            String value = tryLock(key, ttl);
            if (value != null) {
                return value;
            }
            if (System.nanoTime() >= deadline) {
                return null;
            }
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                // 恢复中断标记：吞掉中断信号会让线程池无法正常关闭
                Thread.currentThread().interrupt();
                return null;
            }
        }
    }

    /**
     * 解锁（compare-and-delete，原子执行）。
     *
     * @param key   锁名
     * @param value {@link #tryLock(String, Duration)} 返回的持有者标识
     * @return true = 确实删掉了自己的锁；false = 锁已过期或已不属于自己（说明临界区执行超时，需要关注）
     */
    public boolean unlock(String key, String value) {
        try {
            // KEYS 与 ARGV 分开传，Redis 才能正确做集群分片
            Long deleted = redisTemplate.execute(unlockScript, List.of(key), value);
            boolean released = deleted != null && deleted == 1L;
            if (released) {
                log.debug("解锁成功：key={}", key);
            } else {
                // 常见原因：临界区执行时间超过了 TTL，锁已自动释放并被别人拿走
                log.warn("解锁失败：key={} 已过期或已不是当前持有者（检查 TTL 是否太短）", key);
            }
            return released;
        } catch (RedisConnectionFailureException e) {
            // 解锁失败不抛异常：锁的 TTL 会兜底自动释放，没必要让已经成功的业务再报错
            log.warn("Redis 不可用，解锁未执行，锁将在 TTL 到期后自动释放：key={}", key);
            return false;
        }
    }
}
