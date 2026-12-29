package com.javastudy.stage08.entity;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 用户实体：与 users 表一一对应的 JavaBean。
 *
 * 【本节目标】
 * 1. 认识实体类的固定写法：私有字段 + 无参构造 + getter/setter，Jackson 与 MyBatis 都靠这套约定工作。
 * 2. 理解"字段名 -> 列名"的映射规则（下划线转驼峰）以及 @JsonFormat 对输出格式的控制。
 *
 * 【阅读顺序】
 * 字段 -> 无参构造 -> getter/setter -> toString（调试用）。
 *
 * 【观察点】
 * - MyBatis 默认按"列名 = 属性名"匹配，users 表里的 created_at 对不上 createdAt。
 *   两种解法：写别名 `SELECT created_at AS createdAt`，或打开
 *   mybatis.configuration.map-underscore-to-camel-case: true（本项目用后者，见 application.yml）。
 * - createdAt 是 LocalDateTime：Spring Boot 默认用 ISO-8601 输出（2026-12-29T10:30:00），
 *   前端 new Date("2026-12-29T10:30:00") 能直接解析。这里用 @JsonFormat 固定成
 *   "yyyy-MM-dd HH:mm:ss"，是为了让 curl 输出更好读，同时演示注解的作用。
 * - 实体是"数据库的镜像"，不要塞业务计算字段；接口入参用 dto 包里的类，两者分开。
 *   本工程刻意把 User 直接当出参，是为了少写一层转换；真实项目通常会再转一次 VO。
 */
public class User {

    /** 主键，由数据库自增生成（insert 时通过 useGeneratedKeys 回填） */
    private Long id;

    /** 用户名，表上有唯一约束 */
    private String name;

    /** 邮箱 */
    private String email;

    /** 年龄 */
    private Integer age;

    /** 状态：1 = 正常，0 = 禁用。用 Integer 而不是 boolean，方便以后扩展更多状态值 */
    private Integer status;

    /** 创建时间，由数据库默认值 CURRENT_TIMESTAMP 填充 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    /** 无参构造：Jackson 反序列化、MyBatis 反射赋值都需要它 */
    public User() {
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

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "User{id=" + id + ", name='" + name + "', email='" + email
                + "', age=" + age + ", status=" + status + ", createdAt=" + createdAt + '}';
    }
}
