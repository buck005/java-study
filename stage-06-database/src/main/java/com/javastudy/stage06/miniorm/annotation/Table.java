package com.javastudy.stage06.miniorm.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 【本节目标】
 * 用自定义注解标记「哪个类对应哪张表」，这是所有 ORM 框架（MyBatis-Plus、JPA、Hibernate）的第一块砖。
 *
 * 【阅读顺序】
 * 先看本注解的 @Retention / @Target，再看 SimpleOrm 怎么用反射读它。
 *
 * 【观察点】
 * - RetentionPolicy.RUNTIME 是必须的：默认的 CLASS 策略在运行时读不到，框架就拿不到表名。
 * - Target(TYPE) 限定只能标在类上，标错位置编译器直接报错。
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Table {

    /** 表名；不填则默认用类名（SimpleOrm 里会做「类名 -> 下划线表名」的兜底） */
    String name() default "";

    /** 备注，纯给人看，不参与 SQL 生成 */
    String comment() default "";
}
