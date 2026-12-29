package com.javastudy.stage06.miniorm.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 【本节目标】
 * 用注解声明「Java 字段 -> 数据库列」的映射关系，这就是 MyBatis 的 resultMap / MyBatis-Plus 的 @TableField。
 *
 * 【阅读顺序】
 * 先看属性，再回到 SimpleOrm.insertSql 里看它被怎么拼接。
 *
 * 【观察点】
 * - name 为空时按字段名直接当列名（所以字段尽量用 camelCase，ORM 会帮你转 snake_case）。
 * - 能否为空、长度、默认值这些校验信息本示例不建模，真实框架里由 DDL 或校验注解负责。
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Column {

    /** 列名；留空表示与 Java 字段名一致 */
    String name() default "";

    /** 是否是数据库保留字/需要反引号包裹（本示例统一加反引号，这个属性只作说明） */
    boolean quoted() default false;
}
