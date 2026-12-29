package com.javastudy.stage06.miniorm.entity;

import com.javastudy.stage06.miniorm.annotation.Column;
import com.javastudy.stage06.miniorm.annotation.Id;
import com.javastudy.stage06.miniorm.annotation.Table;

/**
 * 【本节目标】
 * 一个能被 ORM 处理的实体类长什么样：无参构造器 + 私有字段 + 注解 + getter/setter。
 *
 * 【阅读顺序】
 * 先看类上的 @Table、再看 @Id 与 @Column，最后看为什么这里不用 record。
 *
 * 【观察点】
 * - 这里没用 record：MyBatis / JPA 这类框架需要「无参构造 + setter 反射赋值」，
 *   record 没有无参构造也没有 setter，所以实体类仍然是可变 POJO（见阶段 5 的 RecordDemo 结论）。
 * - 字段名是 camelCase，列名是 snake_case，映射关系由 @Column 显式声明（也可以靠默认转换）。
 * - 故意保留 status 这种「数据库用 TINYINT、Java 用 Integer」的字段，提醒类型不完全对称。
 */
@Table(name = "user", comment = "用户表，对应 schema.sql 里的 user 表")
public class User {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "username")
    private String username;

    @Column(name = "nickname")
    private String nickname;

    @Column(name = "email")
    private String email;

    @Column(name = "city")
    private String city;

    @Column(name = "status")
    private Integer status;

    /** 反射映射要求有无参构造器：框架是先 new 再逐个字段塞值，不是调全参构造 */
    public User() {
    }

    public User(String username, String nickname, String email, String city, Integer status) {
        this.username = username;
        this.nickname = nickname;
        this.email = email;
        this.city = city;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    @Override
    public String toString() {
        return "User{id=" + id
                + ", username='" + username + '\''
                + ", nickname='" + nickname + '\''
                + ", email='" + email + '\''
                + ", city='" + city + '\''
                + ", status=" + status + '}';
    }
}
