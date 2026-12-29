package com.javastudy.stage09.dto;

/**
 * 用户对外信息（缓存里存的就是它）。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>说明「缓存里应该存什么样的对象」：只存展示需要的字段，绝不缓存密码哈希。</li>
 *   <li>用 record 让 Java 对象能直接和 JSON 互转（Jackson 对 record 有原生支持）。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code model/User} → 2. 本类（裁剪掉敏感字段）</li>
 *   <li>→ 3. {@code cache/UserCacheService}（序列化成 JSON 塞进 Redis，再读回来）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>Redis 里 value 存的是 JSON 字符串，反序列化时按<b>字段名</b>匹配，
 *       所以改字段名等于让老缓存全部失效（升级时要考虑兼容或直接换 key 前缀）。</li>
 *   <li>为什么不直接缓存 {@code User}：它带 passwordHash，一旦 Redis 被读到，
 *       相当于把整库口令哈希送到攻击者面前。</li>
 * </ul>
 *
 * @param username 登录名
 * @param nickname 昵称
 * @param role     角色名
 */
public record UserInfo(String username, String nickname, String role) {
}
