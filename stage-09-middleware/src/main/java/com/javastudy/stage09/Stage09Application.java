package com.javastudy.stage09;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 阶段 9：中间件与工程化 —— 启动类。
 *
 * <p>【本节目标】</p>
 * <ol>
 *   <li>把「认证（JWT）、授权（RBAC）、缓存（Redis）、分布式锁、限流」五个工程化能力装进一个可运行的服务。</li>
 *   <li>理解 {@code @SpringBootApplication} 背后的自动配置：一个 starter 引进来，
 *       {@code StringRedisTemplate}、{@code ObjectMapper}、{@code PasswordEncoder} 就都有了，
 *       不需要写任何 XML。</li>
 *   <li>体会「中间件不可用时如何优雅降级」：本机没装 Redis，服务照样能启动，
 *       用到缓存的接口返回友好提示而不是 500 堆栈。</li>
 * </ol>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>本类</li>
 *   <li>{@code config/SecurityConfig}（安全的总闸门）</li>
 *   <li>{@code auth/JwtUtil}、{@code auth/JwtAuthenticationFilter}（认证链路）</li>
 *   <li>{@code controller/*}（对外接口）</li>
 *   <li>{@code cache/UserCacheService}（缓存套路与降级）</li>
 *   <li>{@code lock/RedisLockService}、{@code ratelimit/RateLimitInterceptor}（并发控制）</li>
 *   <li>{@code common/*}（统一响应与全局异常）</li>
 *   <li>{@code practice/MiddlewarePractice.md}（动手任务）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>启动日志里应该有「JWT 密钥初始化完成」，说明 {@code app.jwt.secret} 读取成功。</li>
 *   <li>没装 Redis 时启动<b>不会失败</b>：Redis 连接是「第一次用到才连」，不是启动就连。</li>
 *   <li>启动日志里没有 Spring Security 自动生成的随机密码，因为我们提供了自己的
 *       {@code UserDetailsService}（自动配置在检测到它之后就退让了）。</li>
 * </ul>
 *
 * <p>说明：如果本阶段以后要加定时任务（比如定时清理缓存），在这里补一个
 * {@code @EnableScheduling} 即可；当前没有定时任务，所以先不加，避免引入无用的配置。</p>
 */
@SpringBootApplication
public class Stage09Application {

    public static void main(String[] args) {
        SpringApplication.run(Stage09Application.class, args);

        // 启动后打印一份接口清单，省得每次翻 README（真实项目里这种信息交给日志/文档，不在这里打印）
        System.out.println("""
                ================================================================
                 阶段 9 已启动：http://localhost:8080
                 登录             POST /api/auth/login   {"username":"admin","password":"123456"}
                 当前用户         GET  /api/auth/me
                 登录即可访问     GET  /api/profile
                 仅管理员         GET  /api/admin/dashboard
                 缓存演示         GET  /api/cache/users/admin
                 删缓存演示       DELETE /api/cache/users/admin
                 分布式锁演示     POST /api/lock/stock/decrement
                 限流             任意 /api/** 接口，10 秒内同一身份超过 50 次返回 429
                 未启动 Redis 时，缓存/锁接口会降级并提示如何启动 Redis，不会 500
                ================================================================
                """);
    }
}
