package com.javastudy.stage09.config;

import com.javastudy.stage09.ratelimit.RateLimitInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC 配置：把限流拦截器挂到 /api/** 上。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>知道拦截器不是「写上 @Component 就自动生效」，必须在 {@link WebMvcConfigurer} 里注册。</li>
 *   <li>理解 {@code addPathPatterns} / {@code excludePathPatterns} 的优先级与作用范围。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code ratelimit/RateLimitInterceptor} → 2. 本类 → 3. 用 curl 打满阈值观察 429</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>拦截器在 Spring Security 过滤器<b>之后</b>、Controller <b>之前</b>执行，
 *       所以这里能读到 SecurityContext（知道是谁在请求），也才能按用户名限流。</li>
 *   <li>只拦 /api/**：静态资源、/error 不会被限流，否则前端出错时会连带把错误页也限掉。</li>
 *   <li>如果要给某个接口单独放宽/收紧阈值，最省事的做法是排除它，然后在 Controller 里用注解式限流
 *       （练习里可以试）。</li>
 * </ul>
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final RateLimitInterceptor rateLimitInterceptor;

    public WebConfig(RateLimitInterceptor rateLimitInterceptor) {
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(rateLimitInterceptor)
                // 只限业务接口；登录接口也在其中，天然具备防爆破效果
                .addPathPatterns("/api/**")
                .excludePathPatterns("/error")
                // 顺序数字越小越先执行；目前只有一个拦截器，写 1 是为以后加鉴权/日志拦截器留位置
                .order(1);
    }
}
