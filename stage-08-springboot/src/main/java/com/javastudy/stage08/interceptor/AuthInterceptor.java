package com.javastudy.stage08.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.javastudy.stage08.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录态拦截器：从请求头 X-Token 取令牌，与配置里的值比对，不一致直接返回 401 JSON。
 *
 * 【本节目标】
 * 1. 掌握 HandlerInterceptor 的三个回调：preHandle / postHandle / afterCompletion。
 * 2. 记住拦截器与 Filter 的区别与执行顺序（这是面试和排错都会用到的知识）。
 * 3. 学会在拦截器里"手写响应"（不经过 Controller 也能直接返回 JSON）。
 *
 * 【阅读顺序】
 * 字段与构造（注入配置和 ObjectMapper）-> preHandle -> 为什么返回 false 就中断 -> 类尾的对比表。
 *
 * 【观察点】
 * - ★ 执行顺序（一个请求进来）：
 *   Filter（Servlet 容器级，如 CorsFilter、编码过滤器）
 *     -> DispatcherServlet
 *       -> HandlerInterceptor.preHandle（Spring MVC 级，能拿到 HandlerMethod，知道要执行哪个方法）
 *       -> Controller 方法
 *       -> HandlerInterceptor.postHandle（此时视图已渲染，@ResponseBody 场景意义不大）
 *       -> HandlerInterceptor.afterCompletion（无论是否异常都会执行，适合清理 ThreadLocal）
 * - ★ 拦截器 vs Filter：
 *   Filter 属于 Servlet 规范，由 Tomcat 调用，能拦所有请求（包括静态资源、H2 控制台这种非 Spring 路径），
 *     但拿不到"即将执行哪个 Controller 方法"的信息；
 *   Interceptor 属于 Spring MVC，只能拦进入 DispatcherServlet 且被 MVC 匹配的请求，
 *     优点是能拿到 handler、能注入 Spring Bean（本类就注入了配置值和 ObjectMapper）。
 *   前端对照：Filter ≈ Express 全局 app.use（最早执行）；Interceptor ≈ 路由级中间件（知道要命中哪个 handler）。
 * - ★ preHandle 返回 false = 请求到此为止，既不执行 Controller，也不会走 postHandle；
 *   但已经执行的 Filter 的后续逻辑、以及本拦截器的 afterCompletion 仍会执行。
 * - ★ 拦截器是由 Spring 创建的单例 Bean，会被多个请求线程共享，
 *   所以千万不要把"当前请求的数据"存到成员变量里（那会串号），要用方法参数或 ThreadLocal。
 * - OPTIONS 预检请求必须放行：浏览器发预检时不带自定义请求头（包括 X-Token），
 *   如果拦住它，跨域请求会直接失败在预检阶段，且报错信息极具误导性。
 * - 本实现是"演示级"鉴权：真实项目要校验 JWT 签名/过期时间，或者查 Redis 里的会话，
 *   并把解析出来的 userId 放进 request attribute 供后续使用。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(AuthInterceptor.class);

    /** 请求头名：约定用 X- 前缀表示自定义头 */
    private static final String TOKEN_HEADER = "X-Token";

    /** 期望的令牌值，来自 application.yml 的 app.auth.token */
    private final String expectedToken;

    /** Jackson 的 ObjectMapper 由 Boot 自动配置，注入它比自己 new 更稳（共享全局配置） */
    private final ObjectMapper objectMapper;

    public AuthInterceptor(@Value("${app.auth.token:javastudy-token-2026}") String expectedToken,
                           ObjectMapper objectMapper) {
        this.expectedToken = expectedToken;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 1) 预检请求直接放行（浏览器不会在预检里带自定义头）
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }

        // 2) 取令牌并比对
        String token = request.getHeader(TOKEN_HEADER);
        if (expectedToken.equals(token)) {
            return true;
        }

        // 3) 鉴权失败：自己写响应。状态码 401 表示"未认证"（403 才是"已认证但无权限"）
        log.warn("[鉴权失败] {} {} 缺少或错误的 {}，实际值={}",
                request.getMethod(), request.getRequestURI(), TOKEN_HEADER, token);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(
                Result.fail(HttpServletResponse.SC_UNAUTHORIZED, "未登录或 token 无效，请在请求头携带 " + TOKEN_HEADER)));
        // 返回 false：中断后续处理，Controller 不会被调用
        return false;
    }

    /*
     * ==================================================================================
     * 【扩展阅读】Filter / Interceptor / AOP / ControllerAdvice 的定位速查
     *
     * Filter           容器级，包裹整个请求，能改 request/response 包装（如 gzip、跨域、traceId）
     * Interceptor      MVC 级，preHandle 能拿到 handler，适合登录校验、权限、埋点
     * AOP 切面          Bean 级，不看 HTTP，只看方法调用，适合日志、耗时、限流、重试
     * @ControllerAdvice 异常/数据绑定级，负责把异常翻译成统一响应
     *
     * 选择口诀：和 HTTP 报文有关 -> Filter；和"哪个接口"有关 -> Interceptor；
     *          和"哪个方法/什么业务"有关 -> AOP；和"异常怎么返回"有关 -> ControllerAdvice。
     * ==================================================================================
     */
}
