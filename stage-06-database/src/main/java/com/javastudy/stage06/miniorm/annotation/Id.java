package com.javastudy.stage06.miniorm.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 【本节目标】
 * 标记主键字段。ORM 需要它来做三件事：insert 后回填自增主键、update/delete 的 where 条件、按 id 查询。
 *
 * 【阅读顺序】
 * 看完这里，去 SimpleOrm 里找 idField(...) 与 save(...) 的用法。
 *
 * 【观察点】
 * - 一个类只能有一个 @Id，SimpleOrm 会检查，多个就抛异常。
 * - autoIncrement = true 时插入语句里不出现该列，由数据库生成（内存模拟里用一个自增计数器代替）。
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Id {

    /** 是否数据库自增主键；false 表示业务自己赋值（如雪花 id、UUID） */
    boolean autoIncrement() default true;
}
