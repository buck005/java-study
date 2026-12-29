package com.javastudy.stage09.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.javastudy.stage09.common.Result;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * JWT 认证过滤器：把请求头里的 token 换成 Spring Security 认识的「已认证身份」。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>从 {@code Authorization: Bearer xxx} 取出 token，解析出 username 与 role。</li>
 *   <li>构造 {@link UsernamePasswordAuthenticationToken} 放进 SecurityContext，
 *       后面的授权（{@code anyRequest().authenticated()}、{@code @PreAuthorize}）就有依据了。</li>
 *   <li>token 无效时直接返回 401 JSON，而不是让它变成 500 或者 HTML 登录页。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code auth/JwtUtil} → 2. 本类 → 3. {@code config/SecurityConfig#securityFilterChain}（注册位置）</li>
 *   <li>→ 4. {@code controller/AuthController#me}（从 SecurityContext 取当前用户）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>没有 Authorization 头时<b>不报错</b>，直接放行：让后面「需要认证」的规则去返回 401。
 *       这样公开接口（登录）才能正常工作。</li>
 *   <li>权限字符串必须是 {@code ROLE_} + 角色名，因为 {@code hasRole('ADMIN')} 会自动补前缀，
 *       少了前缀就永远匹配不上（典型表现：登录成功但访问管理员接口一直 403）。</li>
 *   <li>为什么用过滤器（Filter）而不是拦截器（HandlerInterceptor）：
 *       <ul>
 *         <li>拦截器在 DispatcherServlet 内部执行，而 Spring Security 的整条链（含授权判断）
 *             都在 DispatcherServlet <b>之前</b>。身份必须在授权判断之前就放进 SecurityContext，
 *             否则过滤器阶段就已经被判定为「未认证」了。</li>
 *         <li>过滤器还能覆盖静态资源、错误页、非 Spring MVC 的请求；拦截器只覆盖进 MVC 的请求。</li>
 *         <li>对照前端：过滤器 ≈ axios 请求拦截器（每个请求先塞 token），但它跑在服务端。</li>
 *       </ul>
 *   </li>
 *   <li>本类被 {@code @Component} 标记，Servlet 容器会「再注册一次」到全局过滤器链。
 *       因为继承了 {@link OncePerRequestFilter}（同一请求只执行一次），不会重复认证；
 *       而且安全链（order = -100）先执行，全局那次会被跳过。</li>
 * </ul>
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private static final String HEADER = "Authorization";
    private static final String PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader(HEADER);

        // 1) 没带 token：放行。是否需要登录，交给 SecurityConfig 的授权规则判断
        if (header == null || !header.startsWith(PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        // 2) 带了 token：解析并写入 SecurityContext
        String token = header.substring(PREFIX.length()).trim();
        try {
            Claims claims = jwtUtil.parseToken(token);
            String username = claims.getSubject();
            String role = claims.get("role", String.class);

            // 三个参数：principal（身份，这里用用户名）、credentials（凭据，认证后不再需要所以为 null）、
            // authorities（权限列表）。hasRole('ADMIN') 需要的是 ROLE_ADMIN，所以这里补前缀。
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    username,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + role)));
            // 记录来源 IP / sessionId 等细节，便于审计（本阶段只是留个钩子）
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

            SecurityContextHolder.getContext().setAuthentication(authentication);
            log.debug("JWT 认证通过：user={}, role={}", username, role);

            filterChain.doFilter(request, response);
        } catch (JwtException | IllegalArgumentException e) {
            // 3) token 无效/过期/被篡改：直接回 401 JSON。
            //    这里必须手动清空上下文，防止同一线程被复用时串用上一个请求的身份。
            SecurityContextHolder.clearContext();
            log.warn("JWT 校验失败：{}", e.getMessage());
            writeUnauthorized(response);
        }
    }

    /** 401 响应体与安全链的 AuthenticationEntryPoint 保持同一形状，前端只需处理一种结构 */
    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(
                Result.error(401, "token 无效或已过期，请重新调用 /api/auth/login 获取")));
    }
}
