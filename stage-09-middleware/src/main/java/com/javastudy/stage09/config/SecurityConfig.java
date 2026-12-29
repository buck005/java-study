package com.javastudy.stage09.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.javastudy.stage09.auth.JwtAuthenticationFilter;
import com.javastudy.stage09.common.Result;
import com.javastudy.stage09.repository.InMemoryUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Spring Security 总配置：认证方式（JWT）、授权规则（谁能访问哪个路径）、异常出口（401/403 JSON）。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>用 Spring Security 6 的 <b>lambda DSL</b> 配出一条无状态（STATELESS）的安全链。</li>
 *   <li>把「登录接口放行、其余全部要登录」这条规则写清楚，并理解为什么这样写。</li>
 *   <li>让未认证 / 无权限的场景返回 JSON，而不是默认的 HTML 登录页或空响应。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@link #passwordEncoder()} → 2. {@link #userDetailsService}</li>
 *   <li>→ 3. {@link #authenticationManager}（登录时被 AuthController 调用）</li>
 *   <li>→ 4. {@link #securityFilterChain}（每个请求都会走这条链）</li>
 *   <li>→ 5. {@code auth/JwtAuthenticationFilter}（链里最关键的一环）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>没有 session：每次请求都靠 Authorization 头自证身份，所以多实例部署不用做会话共享
 *       （对照前端：不再依赖 Cookie，跨域也简单）。</li>
 *   <li>关闭 CSRF 的前提是「不用 Cookie 传身份」；如果以后改成 Cookie 存 token，必须把 CSRF 打开。</li>
 *   <li>{@code @EnableMethodSecurity} 没写的话，{@code @PreAuthorize} 会被<b>静默忽略</b>——
 *       代码看起来有权限控制，实际谁都能进，这是最危险的「配置漏一行」。</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
// 打开方法级安全，@PreAuthorize("hasRole('ADMIN')") 才会生效
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter, ObjectMapper objectMapper) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.objectMapper = objectMapper;
    }

    /**
     * 密码编码器：BCrypt。
     *
     * <p>为什么用它而不是 MD5/自定义：BCrypt 自带盐、可调强度（默认 10 轮），
     * 同一密码每次哈希都不同，抗彩虹表与暴力破解。它同时被「造数据」和「登录校验」使用，
     * 保证两边算法一致。
     *
     * <p>不 Bean 化会怎样：注入 {@code PasswordEncoder} 的地方全部编译不过；
     * 更糟的是自己 new 一个不同强度的实例，导致「密码对但登录失败」。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 把内存用户表翻译成 Spring Security 的 {@link UserDetailsService}。
     *
     * <p>这是「认证数据源」的唯一入口：{@link DaoAuthenticationProvider} 拿着用户名来这里取用户，
     * 再用 {@link PasswordEncoder#matches} 比对密码。换成数据库时只改这一个 Bean。
     *
     * <p>注意类型名冲突：本工程的 {@code com.javastudy.stage09.model.User} 与 Spring Security 的
     * {@code User} 同名，所以这里用全限定名，避免 import 打架。
     */
    @Bean
    public UserDetailsService userDetailsService(InMemoryUserRepository userRepository) {
        return username -> userRepository.findByUsername(username)
                .map(user -> org.springframework.security.core.userdetails.User
                        .withUsername(user.getUsername())
                        .password(user.getPasswordHash())
                        // roles("ADMIN") 会自动加 ROLE_ 前缀，等价于 authorities("ROLE_ADMIN")
                        .roles(user.getRole().name())
                        .build())
                // 抛这个异常是 Spring Security 的约定，会被包装成 BadCredentialsException 交给调用方
                .orElseThrow(() -> new UsernameNotFoundException("用户不存在：" + username));
    }

    /**
     * 认证管理器：登录接口用它来「验用户名密码」。
     *
     * <p>显式声明而不是依赖 Boot 的自动装配，是为了让「用哪个 UserDetailsService、哪个 PasswordEncoder」
     * 一眼可见。{@link ProviderManager} 是安全框架内部的认证调度器，可以挂多个 Provider
     * （比如以后加短信验证码登录、LDAP 登录）。
     *
     * <p>{@code hideUserNotFoundExceptions=true}（默认值，这里写明是为了强调）：
     * 用户不存在时也报「凭据错误」，避免攻击者用它枚举出哪些用户名是真实存在的。
     */
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        // Spring Security 6.4+ 推荐用构造器传入 PasswordEncoder（无参构造已弃用）
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(passwordEncoder);
        provider.setUserDetailsService(userDetailsService);
        provider.setHideUserNotFoundExceptions(true);
        return new ProviderManager(provider);
    }

    /**
     * 安全过滤链：一次请求从上到下经过这些规则。
     *
     * <p>lambda DSL 是 Spring Security 6 的推荐写法，{@code and()} 那套链式 API 已弃用。
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 1) 关 CSRF：CSRF 攻击依赖浏览器自动带 Cookie，而我们的身份放在 Authorization 头里，
                //    浏览器不会自动携带，所以不存在 CSRF 面。不关的话，所有 POST 都必须带 _csrf token。
                .csrf(AbstractHttpConfigurer::disable)
                // 2) 关掉表单登录和 HTTP Basic：登录入口是我们自己的 POST /api/auth/login。
                //    不关的话，未认证请求会被重定向到一个不存在的 /login 页面。
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // 3) 无状态：不创建 HttpSession，SecurityContext 只在当前请求内有效。
                //    （如果保留默认的 IF_REQUIRED，登录态会写进 session，多实例部署时就要做会话共享）
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 4) 授权规则：从上往下匹配，第一个命中的生效，所以「放行」必须写在 anyRequest 之前
                .authorizeHttpRequests(auth -> auth
                        // 登录接口必须匿名可访问，否则就成了「要先登录才能登录」的死循环
                        .requestMatchers("/api/auth/login").permitAll()
                        // 健康检查给容器/K8s 探活用（本阶段没引 actuator，这里先留规则，无副作用）
                        .requestMatchers("/actuator/health").permitAll()
                        // /error 是 Spring Boot 的默认错误分发路径，不放行会让 404 变成 401
                        .requestMatchers("/error").permitAll()
                        // 其余一切（含 /api/auth/me、/api/profile、/api/cache/**、/api/lock/**）都要先认证
                        .anyRequest().authenticated())
                // 5) 认证/授权失败的出口：统一返回 JSON。
                //    不配置的话，未认证会得到 403 + 空响应体，前端拿不到可展示的 message
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(this::writeUnauthorized)
                        .accessDeniedHandler(this::writeForbidden))
                // 6) 把 JWT 过滤器插到「用户名密码过滤器」之前：
                //    这样 token 在授权判断之前就已经变成 Authentication 了
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /** 未认证（没带 token / token 无效）：401 */
    private void writeUnauthorized(HttpServletRequest request,
                                   HttpServletResponse response,
                                   AuthenticationException exception) throws IOException {
        writeJson(response, HttpServletResponse.SC_UNAUTHORIZED,
                Result.error(401, "未认证：请先调用 POST /api/auth/login 拿到 token，再用 Authorization: Bearer <token> 访问"));
    }

    /** 已认证但无权限（角色不匹配）：403。注意与 401 的区别，前端处理方式完全不同 */
    private void writeForbidden(HttpServletRequest request,
                                HttpServletResponse response,
                                AccessDeniedException exception) throws IOException {
        writeJson(response, HttpServletResponse.SC_FORBIDDEN,
                Result.error(403, "无权限：当前账号的角色不允许访问该资源"));
    }

    /** 过滤器阶段没有 @RestControllerAdvice 可用，只能自己把 JSON 写进响应流 */
    private void writeJson(HttpServletResponse response, int status, Result<?> body) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
