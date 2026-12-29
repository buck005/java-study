package com.javastudy.stage09;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 认证链路测试：401 与「登录拿 token」两条主线。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>用 {@code MockMvc} 在不启动真实端口的情况下验证「未认证 → 401」「登录 → 200 + token」。</li>
 *   <li>证明测试环境<b>不需要 Redis</b>：整套测试只走认证链路，缓存/锁逻辑本身具备降级能力，
 *       不会因为本机没装 Redis 而失败。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code config/SecurityConfig}（401 的出口）
 *   <li>→ 2. {@code controller/AuthController#login}（token 的来源）</li>
 *   <li>→ 3. 本类</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>properties 里把 Redis 超时压到 100ms：请求会经过限流拦截器，它会尝试连 Redis；
 *       没装 Redis 时每次尝试都会等超时。压短超时能让测试快 10 倍，也更贴近「本机没 Redis」的真实体验。</li>
 *   <li>断言用 {@code jsonPath("$.code")}：顺带校验了统一响应结构没有跑偏。</li>
 *   <li>第二个用例把 token 真正用在后续请求上 —— 只断言「登录返回了 token」是不够的，
 *       能拿它访问受保护资源才算链路通了。</li>
 * </ul>
 */
@SpringBootTest(properties = {
        // 没装 Redis 时不要让每个请求都等满 1 秒（限流拦截器会访问 Redis）
        "spring.data.redis.timeout=100ms",
        "spring.data.redis.connect-timeout=100ms"
})
@AutoConfigureMockMvc
class AuthFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("未带 token 访问 /api/profile 应返回 401 + JSON 提示")
    void requestWithoutTokenShouldReturn401() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("admin 登录应返回 token，且该 token 能访问受保护接口")
    void loginShouldReturnTokenThatWorks() throws Exception {
        String responseBody = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("admin"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn()
                // 只取 ASCII 的 token 字段，所以不必关心响应的字符集
                .getResponse().getContentAsString();

        String token = objectMapper.readTree(responseBody).path("data").path("token").asText();
        assertThat(token).isNotBlank();

        // 拿 token 真实访问一次受保护接口，确认过滤器能把它还原成 Authentication
        mockMvc.perform(get("/api/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("admin"));
    }
}
