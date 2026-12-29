# 阶段 9 动手任务清单

> 五个任务，从「会用」到「知道生产上为什么这么做」。
> 建议顺序执行：前两个改本工程现有代码就能完成，后三个需要引入新依赖或新思路。
> 每项都写清「目标」和「验收方式」，做完打勾。

---

## 任务 1：用 Redis 存短信/邮箱验证码，5 分钟过期

**目标**

把「验证码」这类**临时、短命、按 key 精确查询**的数据放进 Redis，而不是存进数据库或 JVM 内存。

- 新增 `POST /api/code/send`：入参 `phone`，随机生成 6 位数字，`SETEX code:login:{phone} 300 验证码`，响应里返回验证码（仅教学方便，真实项目必须走短信网关，绝不返回给前端）。
- 新增 `POST /api/code/verify`：入参 `phone` + `code`，比对成功则删除 key 并返回通过；比对失败返回 400。
- 校验通过后**立即删除** key：验证码是一次性的，不删就能被重复使用。

**关键点**

- 用 `StringRedisTemplate#opsForValue().set(key, value, Duration.ofMinutes(5))`，一条命令完成「写值 + 设过期」。
- 不要在代码里手动判断「是否过期」，交给 Redis 的 TTL。
- 加一个「发送频率」限制（同一手机号 60 秒内只能发一次，key 用 `code:limit:{phone}`），否则会被短信轰炸刷爆余额。
- 仍然要保留 Redis 不可用时的降级分支：捕获 `RedisConnectionFailureException`，返回 503 + 引导文案。

**验收方式**

1. `curl -X POST localhost:8080/api/code/send -H 'Content-Type: application/json' -d '{"phone":"13800000000"}'` 拿到验证码。
2. `docker compose exec redis redis-cli ttl code:login:13800000000` 返回接近 300 的秒数。
3. `curl -X POST localhost:8080/api/code/verify ...` 用正确验证码返回通过；再调一次返回「验证码已失效」。
4. 60 秒内重复调用 send，返回 429。

---

## 任务 2：把固定窗口限流改成令牌桶

**目标**

解决固定窗口「窗口边界处可能放过 2 倍流量」的问题：把 `ratelimit/RateLimitInterceptor` 换成令牌桶算法。

- 桶容量 `capacity`（例如 10），每秒补充 `rate` 个令牌（例如 5）。
- 每个请求消耗 1 个令牌；桶空则拒绝（429）。
- 每个 key 需要保存两个状态：`tokens`（当前令牌数）与 `lastRefillMillis`（上次补充时间）。用 Redis Hash 存：`HSET rl:bucket:{key} tokens x lastRefill y`。

**关键点**

- 「读状态 → 算补充 → 判断 → 扣减 → 写回」必须是原子操作，否则并发下会超发令牌。
  实现方式：用 Lua 脚本（`DefaultRedisScript<Long>`），或者在 Redis 里存两个 key 用 `WATCH/MULTI`（不推荐，吞吐差）。
- 计算补充数量：`newTokens = min(capacity, tokens + floor((now - lastRefill) / 1000) * rate)`。
- 保留本地降级分支：桶状态放本地 `ConcurrentHashMap`，精度下降但可用。
- 思考题：为什么令牌桶允许「短时突发」，而漏桶不允许？把你的理解写进类注释。

**验收方式**

1. 用一个脚本在 1 秒内发 30 个请求：前 10 个 200，后面 429。
2. 停 2 秒后再发 10 个：应该有 10 个成功（因为补了 10 个令牌，上限是桶容量）。
3. `redis-cli hgetall rl:bucket:/api/profile:admin` 能看到 `tokens` 和 `lastRefill` 两个字段。
4. 用 Lua 实现时，用 20 个并发请求打同一 key，`tokens` 从不为负。

---

## 任务 3：给缓存加随机过期时间，防缓存雪崩

**目标**

让同一批写入缓存的 key **不要在同一秒集体过期**。

- 修改 `cache/UserCacheService`：TTL 从固定 60 秒改成 `60 + random(0, 30)` 秒。
- 空值哨兵的 TTL 同样加抖动（`30 + random(0, 10)`）。
- 在类注释里补一段说明：为什么雪崩会导致数据库被打穿、抖动为什么能缓解。

**关键点**

- 用 `ThreadLocalRandom.current().nextInt(0, 31)`，不要每次 `new Random()`。
- 抖动范围要明显小于 TTL（否则缓存寿命不可控），一般取 10%~30%。
- 进阶：给热点 key 做「逻辑过期」（value 里存 `expireAt`，异步刷新），彻底避免同一时刻回源。

**验收方式**

1. 连续查 20 个不同用户（可先往 `InMemoryUserRepository` 里造数据），`redis-cli ttl cache:user:xxx` 的返回值不全相同。
2. 观察 61~90 秒之间这些 key 陆续消失，而不是同一秒全部 MISS。
3. 在日志里能看出「同一时刻只有一个请求回源」，而不是几十个一起打到数据库。

---

## 任务 4：用 Redisson 替换手写锁，并写对比说明

**目标**

理解「手写锁能跑通」和「生产可用」之间的差距，用 Redisson 的 `RLock` 替换 `lock/RedisLockService`。

- 在 `pom.xml` 加依赖：`org.redisson:redisson-spring-boot-starter:3.35.0`（版本以 Maven Central 最新稳定版为准）。
- 在 `application.yml` 里补 Redisson 需要的 `spring.data.redis.*` 配置（它默认复用这套配置）。
- 用 `RedissonClient#getLock("lock:stock")`、`tryLock(500, 10, TimeUnit.MILLISECONDS)`、`unlock()` 重写 `LockDemoController` 的加锁部分。
- 写一份对比说明（放在 `redislock.md` 或直接写进本文件末尾），至少覆盖下表：

| 维度 | 手写 `SETNX + Lua` | Redisson `RLock` |
| --- | --- | --- |
| 可重入 | 不支持（同一线程重复加锁会自己把自己锁住） | 支持（用 Hash 记录 `线程标识 -> 重入次数`） |
| 自动续期 | 不支持（TTL 到了就释放，长任务会丢锁） | 支持（看门狗默认每 10 秒续到 30 秒） |
| 等待机制 | 自己 while + sleep 轮询，空耗 QPS | 基于 pub/sub 通知，几乎零空转 |
| 释放安全性 | 需要自己写 Lua 比对 value | 框架内部保证 |
| 故障转移 | 主从切换可能丢锁（异步复制） | 提供 RedLock / 多主方案（有争议，需评估） |
| 引入成本 | 零依赖，逻辑可见 | 多一个较重的依赖，但少踩坑 |

**关键点**

- 不要 `lock.lock()` 无限等待，会占满 Tomcat 线程；用带 `waitTime` 的 `tryLock`。
- `unlock()` 必须放在 `finally`，且只有「拿到了锁」才能调，否则会抛 `IllegalMonitorStateException`。
- 小心重入语义：`tryLock` 成功一次就要 `unlock` 一次，配对写错会永久占锁。

**验收方式**

1. 并发 20 个请求扣库存，仍然是「10 成功 + 10 个库存不足」，且没有出现负数。
2. 用 `redis-cli keys '*stock*'` 观察 Redisson 生成的 key（形如 `redisson_lock__channel:{lock:stock}`）。
3. 把临界区 `Thread.sleep(40000)`（40 秒，超过 30 秒的看门狗周期），验证锁被自动续期、第二个请求一直在等而不是插进去。
4. 对比说明表格填写完整，并写出「什么场景下手写锁就够了」。

---

## 任务 5：用 `@TransactionalEventListener` 保证缓存与数据库最终一致

**目标**

把「更新数据库 → 删缓存」从「两行代码顺序执行」升级为「事务提交后再删缓存」，避免这个经典 bug：
**事务还没提交时就删了缓存，另一个请求读库读到的仍是旧值，又把旧值写回缓存。**

- 给 `InMemoryUserRepository` 加一个「更新昵称」的方法，并包在 `@Transactional` 里（内存版没有真事务，可以用 `TransactionTemplate` 或直接加注解 + 注释说明「真实项目这里必须是数据库事务」）。
- 发布事件：`applicationEventPublisher.publishEvent(new UserUpdatedEvent(username))`。
- 监听方：

```java
@Component
public class UserCacheEvictListener {

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUserUpdated(UserUpdatedEvent event) {
        // 事务提交后再删缓存，读请求才会读到新值
        cacheService.evictUser(event.username());
    }
}
```

- 对比实验：先用 `@EventListener`（事务未提交就执行）跑一遍，再用 `@TransactionalEventListener(AFTER_COMMIT)` 跑一遍，观察缓存里残留旧值的概率。

**关键点**

- `@TransactionalEventListener` 默认 `phase = AFTER_COMMIT`；写成 `@EventListener` 就退化成「同步、事务内执行」，问题依旧。
- 监听器默认同步执行，删缓存失败会怎样？要不要加 `@Async`？加了 `@Async` 又会不会丢事件？把结论写进注释。
- 极端情况（删缓存失败、主从延迟）仍有不一致，生产上要么「延迟双删」，要么订阅 binlog（Canal）异步补偿。
- 想一想：为什么业界更推荐「先更新库，再删缓存」，而不是「先删缓存，再更新库」？

**验收方式**

1. 事务提交前用另一个线程读该用户，看到的是**旧值**；提交后下一次读（缓存已被删）看到新值。
2. 日志里删缓存的时机在 `Transaction committed` 之后。
3. 在注释里写清「为什么必须 AFTER_COMMIT」和「哪些情况仍然不一致」。
