package com.javastudy.stage08.controller;

import com.javastudy.stage08.common.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 最简单的接口 + 配置读取：用来验证"应用真的起来了"。
 *
 * 【本节目标】
 * 1. 用最少代码跑通一次 HTTP 请求，建立信心（业务可以慢慢加，先确认管道通）。
 * 2. 掌握 @Value 读配置、@Value 的默认值语法、Environment 读 profile。
 *
 * 【阅读顺序】
 * 字段上的 @Value -> hello 方法 -> Environment 的用法。
 *
 * 【观察点】
 * - ★ @Value("${app.greeting}") 是从 application.yml 里按 key 取值注入；
 *   写成 @Value("${app.greeting:默认值}") 时，冒号后面是"配置缺失时的兜底值"。
 *   注意 @Value 发生在 Bean 创建阶段（依赖注入时），所以配置改了必须重启；
 *   需要热更新就用 @ConfigurationProperties + @RefreshScope（配合 Spring Cloud Config/Nacos）。
 * - ★ 与 @ConfigurationProperties 的区别：
 *   @Value 适合零散的一两个值；成组配置（app.auth.token、app.auth.expire...）用
 *   @ConfigurationProperties(prefix = "app.auth") 绑定到一个类上，还能做类型转换与校验。
 * - Environment 是 Spring 的"配置总入口"，getActiveProfiles() 能告诉你当前跑在哪个 profile
 *   （本项目没激活任何 profile，所以返回空数组；用 --spring.profiles.active=dev 启动就能看到 dev）。
 * - 这个接口在 WebMvcConfig 的拦截器里被排除（excludePathPatterns），所以不需要 X-Token，
 *   方便健康检查与前端同学第一次访问。
 */
@RestController
@RequestMapping("/api")
public class HelloController {

    /**
     * 读取 application.yml 里的 app.greeting。
     * 冒号后面的"你好"是默认值：万一配置被删掉，应用也不会因为占位符解析失败而启动报错。
     */
    @Value("${app.greeting:你好，Spring Boot}")
    private String greeting;

    /** 配置总入口，由 Spring 注入（不用 new StandardEnvironment()，那会拿不到外部配置） */
    private final Environment environment;

    public HelloController(Environment environment) {
        this.environment = environment;
    }

    /**
     * GET /api/hello?name=前端同学
     *
     * @param name 可选的称呼，defaultValue 保证不传时为"前端同学"
     */
    @GetMapping("/hello")
    public Result<Map<String, Object>> hello(
            @RequestParam(value = "name", defaultValue = "前端同学") String name) {

        // LinkedHashMap 保证 JSON 字段顺序与插入顺序一致，方便肉眼比对
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("message", greeting + "，" + name);
        data.put("applicationName", environment.getProperty("spring.application.name"));
        // 当前激活的 profile：本项目默认没激活任何 profile，所以返回空数组；
        // 用 --spring.profiles.active=dev 启动就能在这里看到 dev
        data.put("activeProfiles", Arrays.asList(environment.getActiveProfiles()));
        data.put("serverTime", LocalDateTime.now().toString());
        data.put("tip", "更多接口请带请求头 X-Token 访问 /api/users");
        return Result.ok(data);
    }
}
