package com.javastudy.stage02.polymorphism;

/**
 * 【本节目标】
 * 1. 写第二个 Payment 实现，体会「同一个接口、不同实现」是怎样替换业务逻辑的。
 * 2. 有意识地重写 default 方法 supportRefund()，展示「默认值 + 个别覆盖」的用法。
 * 3. 为下一节「工厂 + 策略替代 if-else」做好两个可替换的实现。
 *
 * 【阅读顺序】
 * pay -> supportRefund -> channelName。
 *
 * 【观察点】
 * 两个实现类的 pay 方法签名完全一致，所以调用方可以无感替换（这是多态的前提）。
 */
public class WechatPayment implements Payment {

    @Override
    public PayResult pay(String orderNo, long amountInCents) {
        if (amountInCents <= 0) {
            return new Payment.PayResult("Wechat", orderNo, amountInCents, false, "金额必须大于 0");
        }
        return new Payment.PayResult("Wechat", orderNo, amountInCents, true, "已下单，请使用微信扫一扫完成支付");
    }

    /**
     * 假设业务规定微信渠道暂不支持退款，就重写 default 方法返回 false。
     * 调用方统一写 payment.supportRefund()，不需要关心具体是哪个渠道 —— 这就是多态的价值。
     */
    @Override
    public boolean supportRefund() {
        return false;
    }

    @Override
    public String channelName() {
        return "微信支付";
    }
}
