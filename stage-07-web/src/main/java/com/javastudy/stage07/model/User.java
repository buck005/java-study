package com.javastudy.stage07.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 用户实体：一个最普通的 JavaBean。
 *
 * 【本节目标】
 * 1. 认识 Java 实体类的固定套路：私有字段 + 无参构造 + getter/setter，Jackson 才能自动做 JSON 互转。
 * 2. 理解 Jackson 注解如何改变输出的 JSON 结构（这里的 @JsonFormat 控制时间格式）。
 * 3. 记住前端联调最常踩的两个坑：时间被序列化成数组、Long 大整数丢精度。
 *
 * 【阅读顺序】
 * 先看字段与注解 -> 再看无参构造/全参构造 -> 最后看 toString。
 * 使用方：AppLifecycleListener（造假数据）、UserServlet（增删改查）、Stage07Practice（分页与校验练习）。
 *
 * 【观察点】
 * - createdAt 是 LocalDateTime。如果只 new ObjectMapper() 而不注册 JavaTimeModule，
 *   序列化会直接抛异常；注册了但没关掉 WRITE_DATES_AS_TIMESTAMPS，会输出 [2026,12,29,10,30,0] 这种数组。
 *   本项目在 JsonUtil 里关了开关，再用 @JsonFormat 固定成 "yyyy-MM-dd HH:mm:ss"。
 * - 前端 JS 的 Number 只有 53 位精度（最大安全整数 9007199254740991），超过的 Long 会静默丢精度。
 *   所以真实项目里雪花 ID 通常序列化成字符串，写法是 @JsonSerialize(using = ToStringSerializer.class)。
 * - 其它常用注解：JsonProperty 改字段名、JsonIgnore 不输出该字段（比如密码）、
 *   JsonInclude(NON_NULL) 让 null 字段不出现。本类保持最简，只演示时间格式。
 *
 * 对照前端：本类约等于 TS 里的
 * interface User { id: number; name: string; email: string; age: number; createdAt: string }
 * 区别在于 Java 的「字段」和「getter」是两套东西：字段可以是 private，getter 才是对外的协议，
 * Jackson 默认走 getter/setter，所以少了 getter 就会序列化出空对象 {}，这是新手最常遇到的灵异现象。
 */
public class User {

    private Long id;
    private String name;
    private String email;
    private Integer age;

    /**
     * 创建时间。
     *
     * JsonFormat 只影响 JSON 的输入输出格式，不改变内存里的类型（仍是 LocalDateTime）。
     * 不写这行、只靠 JavaTimeModule 时输出是 ISO-8601 的 "2026-12-29T10:30:00"：
     * 前端 new Date("2026-12-29T10:30:00") 在部分浏览器会被当成本地时间，跨时区就容易差 8 小时，
     * 所以团队里通常约定「接口统一输出 yyyy-MM-dd HH:mm:ss 字符串」。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    /**
     * 无参构造：Jackson 反序列化的入口。
     * 它先 new 一个空对象，再按 JSON 的 key 调对应 setter；没有无参构造就会抛
     * InvalidDefinitionException: Cannot construct instance of ...
     */
    public User() {
    }

    /** 全参构造：方便 Listener / 练习代码里一行造数据，不影响 Jackson（它优先用无参构造 + setter）。 */
    public User(Long id, String name, String email, Integer age, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.age = age;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Integer getAge() {
        return age;
    }

    public void setAge(Integer age) {
        this.age = age;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * 只用于控制台排查，不参与 JSON 序列化（Jackson 不会调用 toString）。
     * 注意：真实项目里不要在 toString 中拼接密码、token、身份证等敏感字段，日志泄露比接口泄露更难发现。
     */
    @Override
    public String toString() {
        return "User{id=" + id + ", name='" + name + "', email='" + email
                + "', age=" + age + ", createdAt=" + createdAt + '}';
    }
}
