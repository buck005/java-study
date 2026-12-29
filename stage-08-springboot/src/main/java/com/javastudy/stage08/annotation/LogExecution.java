package com.javastudy.stage08.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 自定义注解：标注在方法上，表示"要记录这个方法的执行日志（参数、耗时、返回值）"。
 *
 * 【本节目标】
 * 1. 掌握自定义注解的 4 个必需元素：@Target / @Retention / @Documented / 属性定义。
 * 2. 理解"注解本身不做任何事，真正干活的是读取它的代码"这一核心认知。
 *
 * 【阅读顺序】
 * 4 个元注解 -> value 属性 -> 谁在用它（aop/LogAspect）。
 *
 * 【观察点】
 * - ★ 注解是"贴在代码上的标签"，Java 编译器不会因为标签不同而改变行为；
 *   必须有另一段代码（这里是 LogAspect）通过反射/字节码去读标签，才有了实际效果。
 *   所以"加了注解没反应"排查的第一步永远是：有没有对应的处理者？处理者有没有被注册成 Bean？
 * - ★ @Retention(RetentionPolicy.RUNTIME)：注解信息保留到运行时，才能被反射读到。
 *   SOURCE（只在源码里，编译丢弃，如 @Override）、CLASS（在 class 文件里但运行时不可见，默认值）。
 *   AOP 要靠运行时反射读注解，所以必须是 RUNTIME。
 * - ★ @Target(ElementType.METHOD)：限定只能贴在方法上。写在类/字段上会直接编译报错，
 *   这种"编译期就把错误挡住"的能力是自定义注解的一大价值。
 * - 属性写法：`String value() default ""` 看起来像方法，其实是注解的属性声明。
 *   名字叫 value 时使用可省略键名：@LogExecution("创建用户")；
 *   如果有多个属性，就得写 @LogExecution(value = "创建用户", slowMs = 100)。
 * - 注解不能有参数、不能继承、不能 throw；属性类型只能是基本类型/String/Class/枚举/注解/它们的数组。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface LogExecution {

    /**
     * 业务描述，仅用于日志可读性，比如 @LogExecution("创建用户")。
     * default "" 表示可以不写：@LogExecution。
     */
    String value() default "";
}
