package com.javastudy.stage09.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求体。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>用 record 表达「不可变的入参」，字段少、样板代码少（Jackson 能直接反序列化 record）。</li>
 *   <li>用 {@code @NotBlank} 在进入业务逻辑之前挡掉空用户名/空密码。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>本类 → 2. {@code controller/AuthController#login}（{@code @Valid} 触发校验）</li>
 *   <li>→ 3. {@code common/GlobalExceptionHandler#handleValidation}（校验失败的统一响应）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>{@code @NotBlank} 和 {@code @NotNull} 不一样：{@code "   "} 能过 NotNull，但过不了 NotBlank。</li>
 *   <li>校验注解写在 record 组件上会自动落到字段和构造参数上，所以不需要额外 getter。</li>
 *   <li>对照前端：等价于表单提交前的那层 rules，但前端校验可以被绕过，后端这层才是必须的。</li>
 * </ul>
 *
 * @param username 登录名，不能为空白
 * @param password 明文密码，只在传输中出现，服务端立刻用 BCrypt 比对后丢弃
 */
public record LoginRequest(
        @NotBlank(message = "用户名不能为空") String username,
        @NotBlank(message = "密码不能为空") String password) {
}
