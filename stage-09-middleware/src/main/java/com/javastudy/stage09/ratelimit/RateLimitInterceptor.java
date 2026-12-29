package com.javastudy.stage09.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.javastudy.stage09.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 固定窗口（Fixed Window）限流拦截器：按「身份 + 接口」限制单位时间内的请求次数。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>掌握最直观的限流算法：用 Redis 的 {@code INCR} + {@code EXPIRE} 做固定窗口计数。</li>
 *   <li>理解为什么限流状态要放在 Redis（多实例共享），以及 Redis 挂掉时为什么可以降级到本地计数。</li>
 *   <li>把限流结果表达清楚：超过阈值返回 HTTP 429 + JSON，前端据此退避重试。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code config/WebConfig}（注册本拦截器）→ 2. 本类</li>
 *   <li>→ 3. {@code application.yml} 里的 app.rate-limit.*（阈值与窗口）</li>
 *   <li>→ 4. {@code practice/MiddlewarePractice.md} 第 2 题（改成令牌桶）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>key 形如 {@code rl:/api/auth/login:admin}；没登录时用 IP 作为身份，避免匿名请求绕开限流。</li>
 *   <li>第一次计数（值为 1）时才设置过期时间，这样窗口是「从第一次请求开始算 10 秒」。</li>
 *   <li>固定窗口的缺点：窗口边界处可能瞬间放过 2 倍流量（第 10 秒末 + 第 11 秒初）。
 *       生产上常用滑动窗口 / 令牌桶 / 漏桶，本阶段先用最简单的一种把「概念 + 降级」跑通。</li>
 *   <li>Redis 不可用时降级为本地 {@link ConcurrentHashMap} 计数：限流精度下降（多实例各算各的），
 *       但服务可用。这个取舍叫「可用性优先」。</li>
 * </ul>
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RateLimitInterceptor.class);

    /** key 前缀：rl = rate limit */
    private static final String KEY_PREFIX = "rl:";

    /** 本地降级计数器的清理阈值：超过这个数量才做一次全量清理，避免每次请求都遍历 */
    private static final int LOCAL_CLEANUP_THRESHOLD = 10_000;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final int limit;
    private final int windowSeconds;

    /** Redis 不可用时的兜底计数器：key 与 Redis 侧一致，value 是「窗口起点 + 计数」 */
    private final Map<String, LocalWindow> localWindows = new ConcurrentHashMap<>();

    public RateLimitInterceptor(StringRedisTemplate redisTemplate,
                                ObjectMapper objectMapper,
                                @Value("${app.rate-limit.limit:50}") int limit,
                                @Value("${app.rate-limit.window-seconds:10}") int windowSeconds) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.limit = limit;
        this.windowSeconds = windowSeconds;
    }

    /**
     * 请求进入 Controller 之前执行。返回 false 表示「到此为止」，响应已经自己写好了。
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {

        String key = KEY_PREFIX + request.getRequestURI() + ":" + resolveIdentity(request);

        long count;
        String mode;
        try {
            // INCR 是原子操作：多实例并发请求也不会算错，这正是要把计数放 Redis 的原因
            Long current = redisTemplate.opsForValue().increment(key);
            count = current == null ? 0L : current;
            if (count == 1L) {
                // 只在窗口的第一个请求上设置过期，窗口到期后 key 自动消失，计数归零
                redisTemplate.expire(key, Duration.ofSeconds(windowSeconds));
            }
            mode = "redis";
        } catch (RedisConnectionFailureException e) {
            // 降级：Redis 挂掉不能把整站打成 503，改为单机内存计数（精度下降但不影响可用性）
            log.warn("Redis 不可用，限流降级为本地内存计数：key={}", key);
            count = incrementLocal(key);
            mode = "local";
        }

        if (count > limit) {
            log.warn("触发限流（{}）：key={}, count={}, limit={}/{}s", mode, key, count, limit, windowSeconds);
            writeTooManyRequests(response, request.getRequestURI());
            return false;
        }

        log.debug("限流计数（{}）：key={}, count={}/{}", mode, key, count, limit);
        return true;
    }

    /**
     * 身份识别：优先用登录用户名，未登录用客户端 IP。
     *
     * <p>为什么不用 sessionId：本工程是无状态的，根本没有 session。
     * 为什么匿名要用 IP：否则攻击者只要不带 token，就永远是同一个 key，直接把自己锁死；
     * 或者反过来，攻击者伪造随机 token 就能绕过限流（无意义，因为伪造的 token 会先被 401）。
     */
    private String resolveIdentity(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // 匿名请求拿到的是 AnonymousAuthenticationToken（principal 是字符串 "anonymousUser"），
        // 不能用它当身份，否则所有匿名请求会被算成同一个人，直接把自己限死
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            return authentication.getName();
        }
        return clientIp(request);
    }

    /** 取真实客户端 IP：经过 Nginx/网关时 RemoteAddr 是代理地址，需要看 X-Forwarded-For 的第一个值 */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /**
     * 本地固定窗口计数：{@code windowStartSecond} 记录窗口起点（秒），过期就重置为 1。
     *
     * <p>用 {@code compute} 保证「判断 + 自增」在同一个 key 的原子更新中完成，
     * 否则并发下会少算。
     */
    private long incrementLocal(String key) {
        long nowSecond = System.currentTimeMillis() / 1000;
        LocalWindow window = localWindows.compute(key, (k, old) -> {
            if (old == null || nowSecond - old.windowStartSecond >= windowSeconds) {
                return new LocalWindow(nowSecond, 1);
            }
            old.count++;
            return old;
        });
        cleanupLocalIfNeeded(nowSecond);
        return window.count;
    }

    /**
     * 本地 map 的「过期清理」：只用「访问到的 key 过期才重置」会导致冷 key 永远留着，
     * 长时间运行就是内存泄漏。所以超过阈值时顺手清一遍过期的。
     */
    private void cleanupLocalIfNeeded(long nowSecond) {
        if (localWindows.size() < LOCAL_CLEANUP_THRESHOLD) {
            return;
        }
        localWindows.entrySet().removeIf(e -> nowSecond - e.getValue().windowStartSecond >= windowSeconds);
    }

    /** 429 + JSON。必须自己写响应体：拦截器阶段抛异常会被包成 500，语义就错了 */
    private void writeTooManyRequests(HttpServletResponse response, String uri) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        // Retry-After 是标准头，告诉客户端（以及 axios/网关）多久后可以重试
        response.setHeader("Retry-After", String.valueOf(windowSeconds));
        response.getWriter().write(objectMapper.writeValueAsString(Result.error(429,
                "请求过于频繁：同一身份在 " + windowSeconds + " 秒内访问 " + uri
                        + " 超过 " + limit + " 次，请 " + windowSeconds + " 秒后再试")));
    }

    /** 本地窗口的可变状态。count 用普通 long 没问题：更新都发生在 compute 的原子块里 */
    private static final class LocalWindow {
        private final long windowStartSecond;
        private long count;

        private LocalWindow(long windowStartSecond, long count) {
            this.windowStartSecond = windowStartSecond;
            this.count = count;
        }
    }
}
