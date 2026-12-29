package com.javastudy.stage09.service;

import com.javastudy.stage09.common.BizException;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 库存服务（内存版），专门用来演示分布式锁。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>提供一个「读 → 判断 → 写」的复合操作，说明这类操作为什么需要加锁。</li>
 *   <li>理解「单机锁（synchronized）只在单 JVM 内有效，多实例部署必须用分布式锁」。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>本类 → 2. {@code lock/RedisLockService}（怎么加锁）</li>
 *   <li>→ 3. {@code controller/LockDemoController}（在锁的保护下调用 {@link #decreaseOne()}）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>这里用 {@link AtomicInteger} 是为了让<b>单机</b>结果稳定可预期。
 *       真实业务里库存在 MySQL 的一个字段上，「select 出来 → 判断 → update 回去」这个组合
 *       不是原子的，多台机器同时扣就会超卖，所以必须靠分布式锁（或
 *       {@code update stock = stock - 1 where stock > 0} 这种数据库原子语句）。</li>
 *   <li>初始库存 10：并发打 20 个请求，应该只有 10 个成功，其余返回「库存不足」。</li>
 * </ul>
 */
@Service
public class StockService {

    /** 初始库存。写成常量便于阅读，真实项目来自数据库 */
    private static final int INITIAL_STOCK = 10;

    private final AtomicInteger stock = new AtomicInteger(INITIAL_STOCK);

    /** 当前库存（只读） */
    public int getStock() {
        return stock.get();
    }

    /**
     * 扣减 1 个库存，返回扣减后的剩余量。
     *
     * <p>注意：方法本身<b>不是</b>线程安全的复合操作（判断和扣减之间没有锁）。
     * 调用方必须先拿到分布式锁再调用它 —— 这正是 LockDemoController 的写法。
     * 这样设计是为了让「锁真的在起作用」这件事看得见。
     *
     * @throws BizException 库存不足时抛出 400，调用方会把这次请求算作失败
     */
    public int decreaseOne() {
        int remaining = stock.decrementAndGet();
        if (remaining < 0) {
            // 扣成负数说明库存已空，回滚这次扣减，保持「库存不会小于 0」的约束
            stock.incrementAndGet();
            throw new BizException(400, "库存不足，扣减失败");
        }
        return remaining;
    }
}
