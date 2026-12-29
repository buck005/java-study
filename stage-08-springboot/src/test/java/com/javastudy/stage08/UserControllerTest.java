package com.javastudy.stage08;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * UserController 的集成测试：真跑 Spring 容器 + 真跑 H2 + 真走拦截器与全局异常处理器。
 *
 * 【本节目标】
 * 1. 掌握 @SpringBootTest + @AutoConfigureMockMvc 这套"不启动真实端口也能测接口"的组合。
 * 2. 理解集成测试与单元测试的边界：这里不 mock 任何东西，测的是"装配是否真的能跑通"。
 * 3. 会用 jsonPath 断言响应体的结构。
 *
 * 【阅读顺序】
 * 类注解 -> page 测试 -> create 测试 -> 校验失败测试。
 *
 * 【观察点】
 * - ★ @SpringBootTest 会启动完整的 ApplicationContext（含自动配置、拦截器、AOP、定时任务），
 *   但默认 webEnvironment = MOCK：不监听 8080 端口，用 MockMvc 在内存里走一遍
 *   DispatcherServlet 的完整流程（Filter 除外）。想测真端口就用 webEnvironment = RANDOM_PORT + TestRestTemplate。
 * - ★ @AutoConfigureMockMvc 才会注入 MockMvc；单独 @SpringBootTest 是拿不到它的。
 * - ★ 测试数据来自 resources/data.sql（10 条），建表来自 schema.sql，
 *   所以测试和"人工 mvn spring-boot:run"看到的是同一套数据 —— 这就是内存库的好处：可重复、无副作用。
 * - ★ 拦截器在测试里同样生效（MockMvc 走的是 DispatcherServlet 的处理器链），
 *   所以请求必须带 X-Token，否则一律 401。token 值从配置读，不硬编码，改配置不用改测试。
 * - ★ 断言用 Hamcrest 的 greaterThanOrEqualTo(10) 而不是 equalTo(10)：
 *   同一个上下文里的测试共享数据库，前面的 create 测试可能已经加了数据，写死 10 会互相影响。
 *   这也是好测试的基本要求：不依赖执行顺序。
 * - 注意 Spring Boot 3.4+ 已废弃 @MockBean（改用 @MockitoBean），本项目不需要任何 mock，
 *   所以完全避开这个坑；真要 mock，请用 org.springframework.test.context.bean.override.mockito.MockitoBean。
 */
@SpringBootTest
@AutoConfigureMockMvc
class UserControllerTest {

    /** MockMvc：不需要真实网络，直接把请求喂给 DispatcherServlet */
    @Autowired
    private MockMvc mockMvc;

    /** 从 application.yml 读 token，避免测试与配置脱节 */
    @Value("${app.auth.token}")
    private String token;

    @Test
    @DisplayName("GET /api/users 返回第一页数据，结构为 {code,message,data:{total,page,size,list}}")
    void pageShouldReturnPagedUsers() throws Exception {
        mockMvc.perform(get("/api/users")
                        .param("page", "1")
                        .param("size", "3")
                        .header("X-Token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("成功"))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(3))
                .andExpect(jsonPath("$.data.list.length()").value(3))
                // 初始 10 条 + 可能的其它测试新增，用 >= 10 保证顺序无关
                .andExpect(jsonPath("$.data.total", greaterThanOrEqualTo(10)));
    }

    @Test
    @DisplayName("POST /api/users 创建成功，返回带 id 与默认 status 的用户")
    void createShouldReturnCreatedUser() throws Exception {
        // 名字加时间后缀，避免与 data.sql 里的数据或其它测试重名（name 上有唯一约束）
        String name = "测试用户" + (System.currentTimeMillis() % 100000);
        String body = """
                {"name":"%s","email":"tester@example.com","age":30}
                """.formatted(name);

        mockMvc.perform(post("/api/users")
                        .header("X-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                // id 由数据库自增生成并通过 @Options(useGeneratedKeys) 回填
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.name").value(name))
                // 请求体没传 status，service 里默认填 1
                .andExpect(jsonPath("$.data.status").value(1))
                // created_at 由数据库默认值填充，回查后应有值
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/users 参数非法时由全局异常处理器返回 400 + code=40001")
    void createWithInvalidBodyShouldReturnParamError() throws Exception {
        String body = """
                {"name":"","email":"not-an-email","age":200}
                """;

        mockMvc.perform(post("/api/users")
                        .header("X-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                // 三个字段同时非法，错误信息应该被拼成一条 message
                .andExpect(jsonPath("$.message").isNotEmpty());
    }
}
