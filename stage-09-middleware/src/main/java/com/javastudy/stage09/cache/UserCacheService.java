package com.javastudy.stage09.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.javastudy.stage09.common.BizException;
import com.javastudy.stage09.dto.UserInfo;
import com.javastudy.stage09.repository.InMemoryUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 用户信息缓存（Cache-Aside 旁路缓存模式），Redis 不可用时自动降级。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>掌握最常用的缓存模式：<b>先读缓存，未命中再读库，然后回写缓存并设过期时间</b>。</li>
 *   <li>理解缓存三大问题（穿透 / 击穿 / 雪崩）分别是什么、在代码里长什么样、怎么防。</li>
 *   <li>做到「Redis 没装也能跑」：捕获 {@link RedisConnectionFailureException} 后直接回源数据库，
 *       并打印一段「怎么启动 Redis」的引导日志，而不是把 500 抛给前端。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code repository/InMemoryUserRepository}（数据源）→ 2. 本类</li>
 *   <li>→ 3. {@code controller/CacheDemoController}（读缓存 / 删缓存）</li>
 *   <li>→ 4. {@code common/GlobalExceptionHandler}（万一异常漏出去，兜底返回 503 + 引导文案）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>第一次请求 {@code source=db}，第二次（60 秒内）{@code source=redis} —— 这就是缓存命中。</li>
 *   <li>查一个不存在的用户：我们把「空值」写进缓存（{@link #NULL_VALUE}），
 *       这样下次同样的请求不会再打到数据库，挡住缓存穿透。</li>
 *   <li>没装 Redis：返回 {@code source=db-fallback}，控制台打印启动 Redis 的引导。
 *       功能可用（只是没缓存效果），服务不会挂、接口不会 500。</li>
 * </ul>
 */
@Service
public class UserCacheService {

    private static final Logger log = LoggerFactory.getLogger(UserCacheService.class);

    /** Redis key 前缀。加业务前缀是铁律：Redis 是共享的，没有前缀迟早和别人撞 key */
    private static final String KEY_PREFIX = "cache:user:";

    /** 正常数据的过期时间。一定要设 TTL，否则缓存永远不失效，数据库改了数据前端永远看不到 */
    private static final Duration TTL = Duration.ofSeconds(60);

    /** 空值标记的过期时间：比正常值短。太长会让「刚注册的用户」一直查不到 */
    private static final Duration NULL_TTL = Duration.ofSeconds(30);

    /** 缓存穿透防护用的哨兵值（也可以用 "null" / "{}"，统一成常量最不容易写错） */
    private static final String NULL_VALUE = "__NULL__";

    /** Redis 不可用时的引导日志，只写一次模板，避免每处都复制粘贴 */
    private static final String REDIS_GUIDE = String.join("\n",
            "Redis 连接失败，本次请求已降级为「直接查内存库」（功能可用，但没有缓存效果）。",
            "要体验完整功能，请在 stage-09-middleware 目录执行：",
            "    docker compose up -d",
            "或者本机安装：",
            "    brew install redis && brew services start redis",
            "验证：redis-cli ping 应返回 PONG。本次请求不会因此失败。");

    private final StringRedisTemplate redisTemplate;
    private final InMemoryUserRepository userRepository;
    private final ObjectMapper objectMapper;

    public UserCacheService(StringRedisTemplate redisTemplate,
                            InMemoryUserRepository userRepository,
                            ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 查询用户信息（走缓存）。
     *
     * <p>Cache-Aside 的完整流程：
     * <ol>
     *   <li>读缓存命中 → 直接返回（顺便把 JSON 反序列化成对象）</li>
     *   <li>命中「空值哨兵」→ 说明之前查过且库里没有，直接报不存在（挡住穿透）</li>
     *   <li>未命中 → 读数据库 → 写回缓存（设 TTL）→ 返回</li>
     *   <li>Redis 挂了 → 降级为直接读数据库，并打印引导日志</li>
     * </ol>
     */
    public CachedUser getUser(String username) {
        String key = KEY_PREFIX + username;

        try {
            String cached = redisTemplate.opsForValue().get(key);

            // 2) 命中的是「空值哨兵」：库里确实没有这个人，直接返回 404，不再打数据库
            if (NULL_VALUE.equals(cached)) {
                log.debug("命中空值缓存，挡住一次穿透：key={}", key);
                throw new BizException(404, "用户不存在（命中了缓存的空值，这次请求没有打到数据库）");
            }

            // 1) 正常命中
            if (cached != null) {
                log.debug("缓存命中：key={}", key);
                return new CachedUser(objectMapper.readValue(cached, UserInfo.class), "redis");
            }

            // 3) 未命中：回源数据库
            log.debug("缓存未命中，回源数据库：key={}", key);
            UserInfo fromDb = loadFromDb(username);
            if (fromDb == null) {
                // 缓存穿透防护：把「不存在」也缓存起来（TTL 更短），防止恶意用不存在的 id 打库
                redisTemplate.opsForValue().set(key, NULL_VALUE, NULL_TTL);
                throw new BizException(404, "用户不存在");
            }
            // 写回缓存并设置 TTL。
            // 防「雪崩」的进阶做法：TTL 上再加一个随机抖动（例如 60s + 0~30s 随机），
            // 避免同一批 key 在同一秒集体过期把数据库打穿（练习任务里有这一项）。
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(fromDb), TTL);
            return new CachedUser(fromDb, "db");
        } catch (RedisConnectionFailureException e) {
            // 4) 降级：Redis 不可用不能影响主流程。注意这里 catch 的是具体异常，
            //    不要 catch Exception —— 那样会把真正的 bug（比如空指针）也当成「降级」吞掉。
            log.warn(REDIS_GUIDE);
            UserInfo fromDb = loadFromDb(username);
            if (fromDb == null) {
                throw new BizException(404, "用户不存在");
            }
            return new CachedUser(fromDb, "db-fallback");
        } catch (JsonProcessingException e) {
            // 缓存里是脏数据（比如手工改了值、字段结构升级过）：删掉它，降级回源，不能让脏数据卡死接口
            log.warn("缓存内容无法反序列化，已删除脏 key：key={}，原因={}", key, e.getMessage());
            safeDelete(key);
            UserInfo fromDb = loadFromDb(username);
            if (fromDb == null) {
                throw new BizException(404, "用户不存在");
            }
            return new CachedUser(fromDb, "db");
        }
    }

    /**
     * 删除缓存（缓存失效）。
     *
     * <p>为什么更新数据时是「先更新数据库，再删除缓存」，而不是「更新缓存」：
     * <ul>
     *   <li>更新缓存要自己处理并发写的先后顺序，两个并发请求可能让缓存停留在旧值上；</li>
     *   <li>删除缓存更简单，下次读自然回源，属于「懒加载」，也不浪费缓存空间；</li>
     *   <li>「先删缓存再更新库」在并发下会出现「旧值被重新写回缓存」的经典问题，
     *       所以业界共识是 <b>先写库、后删缓存</b>（仍有极小概率不一致，需要靠延迟双删/订阅 binlog 兜底）。</li>
     * </ul>
     *
     * @return 给前端看的说明文案
     */
    public String evictUser(String username) {
        String key = KEY_PREFIX + username;
        try {
            Boolean deleted = redisTemplate.delete(key);
            log.debug("删除缓存：key={}, deleted={}", key, deleted);
            return "已删除缓存 " + key + "（真实业务里这一步发生在「更新数据库成功之后」）";
        } catch (RedisConnectionFailureException e) {
            // 删缓存失败不影响业务正确性（数据库才是权威数据源），只记录日志
            log.warn(REDIS_GUIDE);
            return "Redis 不可用，缓存没删掉；不过缓存有 60 秒 TTL，过期后会自动回源到最新数据";
        }
    }

    /** 查数据库（本例是内存表）。返回 null 表示确实不存在，便于上层区分「不存在」和「查询失败」 */
    private UserInfo loadFromDb(String username) {
        return userRepository.findByUsername(username)
                .map(user -> new UserInfo(user.getUsername(), user.getNickname(), user.getRole().name()))
                .orElse(null);
    }

    /** 删除脏数据时用：删失败了也不能让整个请求失败，所以把异常压住只打日志 */
    private void safeDelete(String key) {
        try {
            redisTemplate.delete(key);
        } catch (RedisConnectionFailureException e) {
            log.warn("删除脏 key 失败（Redis 不可用）：key={}", key);
        }
    }

    /**
     * 查询结果 + 数据来源，方便在响应里直接看到「这次是缓存命中还是回源」。
     *
     * @param user   用户信息
     * @param source redis = 缓存命中；db = 回源数据库并已写回缓存；db-fallback = Redis 不可用时的降级
     */
    public record CachedUser(UserInfo user, String source) {
    }
}
