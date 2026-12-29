package com.javastudy.stage09.controller;

import com.javastudy.stage09.auth.JwtUtil;
import com.javastudy.stage09.auth.LoginRequest;
import com.javastudy.stage09.common.BizException;
import com.javastudy.stage09.common.Result;
import com.javastudy.stage09.dto.TokenResponse;
import com.javastudy.stage09.model.User;
import com.javastudy.stage09.repository.InMemoryUserRepository;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 认证接口：登录拿 token、查看当前登录人。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>完成「用户名密码 → 校验 → 签发 JWT」这条主链路。</li>
 *   <li>演示如何从 SecurityContext 里取当前用户（而不是再从请求里解析一遍 token）。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code auth/JwtUtil} → 2. 本类 → 3. 前端保存 token</li>
 *   <li>→ 4. {@code auth/JwtAuthenticationFilter}（下一个请求带着 token 回来）</li>
 *   <li>→ 5. {@code controller/ProfileController}（验证 token 真的能换到权限）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>校验密码这件事<b>不在这里写</b>：交给 {@link AuthenticationManager}，
 *       它内部用 DaoAuthenticationProvider + BCrypt 完成。写在这里就等于把安全策略散落各处。</li>
 *   <li>登录失败统一提示「用户名或密码错误」，不区分是哪个错 —— 防止账号枚举。</li>
 *   <li>登录接口也是被限流拦的（/api/** 都在拦截器范围内），天然具备一定的防爆破能力。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final InMemoryUserRepository userRepository;

    public AuthController(AuthenticationManager authenticationManager,
                          JwtUtil jwtUtil,
                          InMemoryUserRepository userRepository) {
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    /**
     * 登录。
     *
     * <p>请求：{@code POST /api/auth/login}，body 为 {@code {"username":"admin","password":"123456"}}。
     * <p>响应：{@code {"code":0,"message":"ok","data":{"token":"eyJ...","username":"admin","role":"ADMIN","expiresIn":3600}}}
     */
    @PostMapping("/login")
    public Result<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication;
        try {
            // 这里只做「认证」：用户名密码对不对。失败会抛 BadCredentialsException（AuthenticationException 的子类）
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (AuthenticationException e) {
            // 不把 e.getMessage() 返回给前端：里面可能包含「用户不存在」这类可用于枚举的信息
            throw new BizException(401, "用户名或密码错误");
        }

        // 认证通过后再取角色，用于签发 token。正常情况下这里一定查得到
        User user = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new BizException(401, "用户不存在"));

        String token = jwtUtil.generateToken(user.getUsername(), user.getRole());
        return Result.ok(new TokenResponse(
                token, user.getUsername(), user.getRole().name(), jwtUtil.getExpireSeconds()));
    }

    /**
     * 当前登录人信息。
     *
     * <p>因为 /api/auth/me 不在放行名单里，走到这里时一定已经过了 {@code JwtAuthenticationFilter}，
     * 所以直接读 SecurityContext 即可 —— 这就是「无状态认证」的便利：身份由 token 携带，无需查 session。
     */
    @GetMapping("/me")
    public Result<Map<String, Object>> me() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // 理论上不会为空（授权规则已拦住），但显式判断比 NPE 好排查
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new BizException(401, "未登录");
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("username", authentication.getName());
        // 权限列表形如 ["ROLE_ADMIN"]，前端可据此判断是否展示管理入口
        data.put("authorities", authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList());
        return Result.ok(data);
    }
}
