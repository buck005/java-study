package com.javastudy.stage09.dto;

/**
 * 登录成功后返回给前端的数据。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>明确「客户端需要什么」：token（后续请求的通行证）、username/role（用于界面展示）、
 *       expiresIn（剩余有效期，前端可以据此提前刷新）。</li>
 *   <li>用 record 保证响应对象不可变，也省掉一堆 getter。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code controller/AuthController#login} 生成它 → 2. 前端保存 token</li>
 *   <li>→ 3. {@code auth/JwtAuthenticationFilter} 下一个请求把它读回来</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>响应里<b>没有</b>密码、密码哈希 —— DTO 的第一职责就是只暴露该暴露的字段。</li>
 *   <li>不要返回刷新 token 之外的敏感信息；真实项目还会返回 refreshToken，本阶段省略。</li>
 *   <li>{@code role} 是给前端做「按钮级」显隐用的，后端仍必须自己校验（前端校验只是体验）。</li>
 * </ul>
 *
 * @param token      JWT 字符串，前端存起来，后续放进 Authorization 头
 * @param username   登录名
 * @param role       角色名（USER / ADMIN）
 * @param expiresIn  token 有效期（秒）
 */
public record TokenResponse(String token, String username, String role, long expiresIn) {
}
