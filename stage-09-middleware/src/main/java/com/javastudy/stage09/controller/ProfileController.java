package com.javastudy.stage09.controller;

import com.javastudy.stage09.common.Result;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 授权演示接口：同样的 token，不同角色能访问的东西不一样。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>验证 RBAC：USER 只能进 /api/profile，ADMIN 才能进 /api/admin/dashboard。</li>
 *   <li>掌握 {@code @PreAuthorize} 的用法，以及它依赖 {@code @EnableMethodSecurity} 这一点。</li>
 *   <li>分清「路径级授权」（SecurityConfig 里的 anyRequest().authenticated()）与
 *       「方法级授权」（这里的注解）：前者管「要不要登录」，后者管「什么角色能调」。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code config/SecurityConfig}（路径级规则 + @EnableMethodSecurity）</li>
 *   <li>→ 2. 本类 → 3. 用 user / admin 两个账号分别 curl，观察 403</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>{@code hasRole('ADMIN')} 会自动拼成 {@code ROLE_ADMIN}，所以过滤器里必须写
 *       {@code new SimpleGrantedAuthority("ROLE_" + role)}；两边前缀必须严格对应。</li>
 *   <li>没有权限时抛的是 {@code AccessDeniedException}，被 GlobalExceptionHandler 转成 403 JSON。</li>
 *   <li>前端对照：这类接口返回 403 时，前端应提示「无权限」，而不是跳登录页（401 才跳登录页）。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api")
public class ProfileController {

    /** 登录即可访问：不额外要求角色，只要 SecurityContext 里有认证信息就能进 */
    @GetMapping("/profile")
    public Result<Map<String, Object>> profile(Authentication authentication) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("message", "你已通过 JWT 认证，能看到这份个人资料");
        data.put("username", authentication.getName());
        data.put("authorities", authentication.getAuthorities().toString());
        return Result.ok(data);
    }

    /**
     * 仅管理员可访问：方法级授权。
     *
     * <p>{@code hasRole('ADMIN')} 等价于 {@code hasAuthority('ROLE_ADMIN')}；
     * 用 {@code user/123456} 的 token 调用会得到 403 + "无权限：当前账号的角色不允许访问该资源"。
     */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/dashboard")
    public Result<Map<String, Object>> adminDashboard(Authentication authentication) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("message", "欢迎，管理员。这里是只有 ADMIN 能看到的看板数据");
        data.put("operator", authentication.getName());
        data.put("userCount", 2);
        data.put("redisHint", "如果要看缓存/锁的真实效果，记得先启动 Redis");
        return Result.ok(data);
    }
}
