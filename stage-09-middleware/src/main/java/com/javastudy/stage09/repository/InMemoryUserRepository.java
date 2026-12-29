package com.javastudy.stage09.repository;

import com.javastudy.stage09.model.Role;
import com.javastudy.stage09.model.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存用户表（替代真实数据库，让本阶段专注在中间件上）。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>用 {@link ConcurrentHashMap} 模拟一张 user 表：初始化两条数据，支持按用户名查询。</li>
 *   <li>在构造器里把明文密码 {@code 123456} 用 BCrypt 编码一次，之后内存里只有哈希。</li>
 *   <li>理解「Repository 只负责存取数据，认证逻辑不写在这里」的分层边界。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>本类 → 2. {@code config/SecurityConfig#userDetailsService}（把实体转成 UserDetails）</li>
 *   <li>→ 3. {@code controller/AuthController#login}（认证通过后按 username 取角色）</li>
 *   <li>→ 4. {@code cache/UserCacheService}（缓存不存在时回源到本类）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>构造器执行时日志里没有明文密码：编码完成后明文变量就被丢弃了。</li>
 *   <li>同一个密码 {@code 123456} 两次 encode 得到的哈希<b>不一样</b>（BCrypt 每次生成随机盐），
 *       所以校验密码不能用 {@code equals}，必须用 {@code passwordEncoder.matches(raw, hash)}。</li>
 *   <li>换成真实数据库时，只需要把本类替换成 JPA/MyBatis 实现，其他代码一行都不用改
 *       ——这就是「面向接口 + 分层」的价值（本例为了少写文件没有抽接口，注释里点明即可）。</li>
 * </ul>
 */
@Repository
public class InMemoryUserRepository {

    /** key 是 username，value 是用户对象；ConcurrentHashMap 保证并发读写安全 */
    private final Map<String, User> users = new ConcurrentHashMap<>();

    /**
     * @param passwordEncoder 由 SecurityConfig 提供的 BCryptPasswordEncoder。
     *                        注入而不是 new，是为了保证「入库加密」和「登录校验」用的是同一个编码器，
     *                        否则算法/强度不一致会出现「密码明明对却登录失败」。
     */
    public InMemoryUserRepository(PasswordEncoder passwordEncoder) {
        // 明文只在这里出现一次，encode 之后立刻丢弃 —— 数据库/内存里永远只有哈希
        users.put("admin", new User("admin", passwordEncoder.encode("123456"), Role.ADMIN, "管理员"));
        users.put("user", new User("user", passwordEncoder.encode("123456"), Role.USER, "普通用户"));
    }

    /**
     * 按用户名查询。返回 Optional 而不是 null：
     * 调用方必须显式处理「查不到」的情况，避免 NullPointerException。
     */
    public Optional<User> findByUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(users.get(username));
    }

    /** 只读视图，供调试接口使用（真实项目里这种全表查询要加分页） */
    public List<User> findAll() {
        return List.copyOf(users.values());
    }
}
