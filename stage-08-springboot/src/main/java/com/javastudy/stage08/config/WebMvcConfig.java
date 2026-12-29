package com.javastudy.stage08.config;

import com.javastudy.stage08.interceptor.AuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC 的定制入口：注册拦截器、配置跨域。
 *
 * 【本节目标】
 * 1. 掌握 WebMvcConfigurer 这个"扩展点接口"，理解 Boot 的自动配置 + 用户定制如何共存。
 * 2. 记住拦截器注册的三件套：addInterceptor / addPathPatterns / excludePathPatterns。
 * 3. 理解 CORS 到底在解决什么问题，以及前后端分离项目里怎么配。
 *
 * 【阅读顺序】
 * 类注解 -> 构造注入 -> addInterceptors -> addCorsMappings。
 *
 * 【观察点】
 * - ★ @Configuration 的作用：声明本类是"配置类"，会被组件扫描注册成 Bean；
 *   它内部被 @Bean 标注的方法返回值也会被注册成 Bean（本类没有 @Bean 方法，所以只做注册逻辑）。
 *   CGLIB 会给配置类生成子类，保证 @Bean 方法在多次调用时返回同一个实例（单例语义）。
 * - ★ 为什么实现 WebMvcConfigurer 而不是继承 WebMvcConfigurationSupport？
 *   实现接口是"增量定制"：Spring Boot 的 WebMvcAutoConfiguration 仍然生效，只是在它基础上叠加你的配置；
 *   继承 WebMvcConfigurationSupport 会触发条件注解失效（@ConditionalOnMissingBean(WebMvcConfigurationSupport.class)），
 *   导致 Boot 自带的静态资源映射、消息转换器等全部不装配 —— 这是老项目里常见的坑。
 * - ★ 拦截器路径匹配规则：
 *    addPathPatterns("/api/**") 只拦 /api 下的请求；
 *    excludePathPatterns 用来放行健康检查、登录、H2 控制台、Swagger 文档等。
 *    注意 H2 控制台（/h2-console）是独立的 Servlet，本来就不经过 DispatcherServlet，拦不到；
 *    但为了表达意图仍然可以显式排除。
 * - ★ CORS 是什么：浏览器的同源策略默认禁止前端页面（http://localhost:5173）向
 *   不同源的接口（http://localhost:8080）发请求。服务端返回 Access-Control-Allow-Origin 等响应头后，
 *    浏览器才放行。所以跨域是"浏览器拦的"，不是"服务器拒的" —— 用 curl/Postman 永远测不出跨域问题。
 * - allowedOriginPatterns("*") 与 allowedOrigins("*") 的区别：
 *    前者支持通配符（如 https://*.example.com），且能与 allowCredentials(true) 共存；
 *    后者写 "*" 时不允许再配 allowCredentials(true)（浏览器规范禁止，Spring 会直接抛异常）。
 *    本项目不需要带 Cookie，所以 credentials 关掉。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    /** 拦截器本身是 @Component，注入进来后由我们决定挂到哪些路径上 */
    private final AuthInterceptor authInterceptor;

    public WebMvcConfig(AuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    /**
     * 注册拦截器。
     * <p>
     * order 决定多个拦截器的执行顺序（数字小的先执行）；这里只有一个，写出来是为了示意。
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                // /api/hello 用作健康检查与首次访问，不要求 token
                .excludePathPatterns("/api/hello")
                .order(1);
    }

    /**
     * 跨域配置。
     * <p>
     * 这里配在 MVC 层（等价于给每个 HandlerMapping 挂 CorsInterceptor）。
     * 另一种做法是写一个 CorsFilter，优先级更高、覆盖更广（连未匹配到 Handler 的请求也能带上响应头），
     * 生产环境更推荐 Filter 方案，尤其是接口返回 401/404 时也想让前端读到响应体的场景。
     * <p>
     * maxAge(3600) 告诉浏览器"预检结果缓存 1 小时"，避免每个请求都先发一次 OPTIONS（预检本身是两次往返）。
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("X-Trace-Id")
                .allowCredentials(false)
                .maxAge(3600);
    }
}
