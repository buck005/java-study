package com.javastudy.stage09.model;

/**
 * 用户实体（内存版，对应数据库里的一张 user 表）。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>区分「密码」和「密码哈希」：实体里只允许出现 {@code passwordHash}。</li>
 *   <li>理解为什么服务端永远不保存、不返回明文密码。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code model/Role} → 2. 本类 → 3. {@code repository/InMemoryUserRepository}（造数据的地方）</li>
 *   <li>→ 4. {@code config/SecurityConfig}（把实体翻译成 Spring Security 的 UserDetails）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>字段全部 final：用户对象一旦创建就不可变，避免「某处顺手把 role 改成 ADMIN」。</li>
 *   <li>{@link #toString()} 故意不打印密码哈希：日志里泄哈希也等于泄露口令（可被离线爆破）。</li>
 * </ul>
 *
 * <p>为什么必须用 BCrypt 存密码，而不是明文或 MD5：</p>
 * <ul>
 *   <li>明文：数据库一旦被拖库，所有用户的所有网站账号全裸（很多人复用密码）。</li>
 *   <li>MD5/SHA1：速度太快，显卡每秒可以试几十亿次，8 位密码几分钟就爆完。</li>
 *   <li>BCrypt：自带随机盐（同样的密码每次哈希结果都不同），并且<b>故意很慢</b>，
 *       还可以通过 cost 参数调慢，让暴力破解成本高到不划算。</li>
 * </ul>
 */
public class User {

    /** 登录名，全局唯一（本例用 Map 的 key 保证） */
    private final String username;

    /** BCrypt 哈希串，形如 $2a$10$...，长度 60；它<b>不是</b>加密后的明文，无法还原 */
    private final String passwordHash;

    /** 角色，决定能访问哪些资源 */
    private final Role role;

    /** 昵称，仅用于展示（证明返回给前端的数据可以不带密码） */
    private final String nickname;

    public User(String username, String passwordHash, Role role, String nickname) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.nickname = nickname;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public String getNickname() {
        return nickname;
    }

    /**
     * 注意：这里刻意不输出 passwordHash。
     * 只要对象被 log.info("{}", user) 打印，就不会把密码哈希带进日志文件。
     */
    @Override
    public String toString() {
        return "User{username='" + username + "', role=" + role + ", nickname='" + nickname + "'}";
    }
}
