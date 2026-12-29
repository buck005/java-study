package com.javastudy.stage02.polymorphism;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 【本节目标】
 * 1. 用「注册表 + 工厂方法」把「根据渠道码选实现」这件事收敛到一个地方。
 * 2. 理解它为什么优于一长串 if-else：调用方只依赖接口，新增实现只需注册，不用改调用方。
 * 3. 看到 static 初始化块、final 类 + private 构造器（工具类不该被实例化）的实际用法。
 *
 * 【阅读顺序】
 * 静态注册表字段 -> static 初始化块 -> of(code) 工厂方法 -> register 运行时注册 -> supportedCodes。
 *
 * 【观察点】
 * of("unionpay") 抛出的异常信息里列出了当前支持的渠道，这是很实用的错误设计。
 */
public final class PaymentFactory {

    // 用 LinkedHashMap 而不是 HashMap：保证 supportedCodes() 的输出顺序稳定，日志和测试更好读
    private static final Map<String, Payment> REGISTRY = new LinkedHashMap<>();

    // static 初始化块：类第一次被加载时执行一次，适合做「静态注册」
    static {
        register("alipay", new AlipayPayment());
        register("wechat", new WechatPayment());
    }

    // 工具类不需要实例：private 构造器 + final class 是两个常见手段（更严格可用枚举单例）
    private PaymentFactory() {
    }

    /**
     * 工厂方法：调用方只需要一个渠道码，拿到的永远是 Payment 接口。
     * 这是「策略模式」的入口 —— 每个实现类就是一种策略，运行期决定用哪一个。
     */
    public static Payment of(String code) {
        if (code == null) {
            throw new IllegalArgumentException("支付渠道不能为 null");
        }
        Payment payment = REGISTRY.get(code.toLowerCase());
        if (payment == null) {
            // 把可选值带进异常信息，排查问题时不用去看代码
            throw new IllegalArgumentException("不支持的支付方式：" + code + "，可选值：" + REGISTRY.keySet());
        }
        return payment;
    }

    /**
     * 运行时注册：想加一种支付方式，只要写一个新的 Payment 实现并调用这个方法，
     * 所有已经写好的下单、退款、对账代码一行都不用改（开闭原则：对扩展开放，对修改关闭）。
     */
    public static void register(String code, Payment payment) {
        if (code == null || code.isBlank() || payment == null) {
            throw new IllegalArgumentException("code 与 payment 都不能为空");
        }
        REGISTRY.put(code.toLowerCase(), payment);
    }

    /**
     * 返回不可修改的视图，防止调用方绕过 register 直接改内部 Map。
     * 封装不仅适用于对象字段，也适用于类的静态状态。
     */
    public static Set<String> supportedCodes() {
        return Collections.unmodifiableSet(REGISTRY.keySet());
    }
}
