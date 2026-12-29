package com.javastudy.stage09.model;

/**
 * 角色枚举 —— RBAC（基于角色的访问控制）里的 R。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>用枚举表达「有限的角色集合」，而不是用散落各处的字符串 "admin" / "ADMIN"。</li>
 *   <li>理解 Spring Security 的约定：{@code Role.ADMIN} 对应权限字符串 {@code ROLE_ADMIN}，
 *       所以 {@code hasRole('ADMIN')} 与 {@code hasAuthority('ROLE_ADMIN')} 是等价的。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>本枚举 → 2. {@code model/User}（把角色挂在用户上）</li>
 *   <li>→ 3. {@code repository/InMemoryUserRepository}（谁是什么角色在这里决定）</li>
 *   <li>→ 4. {@code controller/ProfileController}（用 {@code @PreAuthorize} 校验角色）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>枚举名会被原样写进 JWT 的 {@code role} 声明和 {@code ROLE_} 前缀里，
 *       前端拿到 role 后可以用它控制按钮的显示/隐藏（但真正的校验必须在后端）。</li>
 *   <li>不用枚举而用 String 会怎样：拼错 {@code "ADMIM"} 编译器不报错，
 *       运行时就是「明明有权限却 403」，排查成本极高。</li>
 * </ul>
 */
public enum Role {

    /** 普通用户：登录后能访问 /api/profile 这类「登录即可」的资源 */
    USER,

    /** 管理员：在普通用户基础上，额外能访问 /api/admin/** */
    ADMIN
}
