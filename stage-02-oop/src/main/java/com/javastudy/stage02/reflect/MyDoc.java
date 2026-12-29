package com.javastudy.stage02.reflect;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 【本节目标】
 * 1. 学会定义一个自定义注解：@interface + 元注解（@Retention、@Target）+ 注解属性。
 * 2. 理解 @Retention(RUNTIME) 的含义：只有运行时保留，反射才能读到它。
 * 3. 知道 @Target 的作用：限制注解能贴在哪里（字段、方法、类……），写错位置编译期就报错。
 *
 * 【阅读顺序】
 * 元注解（@Retention / @Target）-> 注解属性（value / author / order）-> 默认值的含义。
 *
 * 【观察点】
 * 注解本身不做任何事，它只是「贴在代码上的元数据」，真正干活的是读取它的反射代码（见 ReflectionDemo）。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.METHOD})
public @interface MyDoc {

    /**
     * value 是特殊属性名：使用时可省略 "value ="，直接写 @MyDoc("说明")。
     * 属性类型只允许：基本类型、String、Class、枚举、注解，以及它们的数组。
     */
    String value() default "";

    /**
     * default 表示不写这个属性时取默认值。没有 default 的属性是「必填项」，使用时必须赋值。
     */
    String author() default "unknown";

    /**
     * 用来给字段排序，模拟「按注解顺序输出字段文档」的场景。
     */
    int order() default 0;
}
