package com.javastudy.stage02.polymorphism;

/**
 * 【本节目标】
 * 1. 写第一个 Payment 实现，掌握 implements 的写法与接口方法签名的一致性要求。
 * 2. 学会在实现里做「参数校验 + 返回结果对象」，而不是抛异常或返回 null。
 * 3. 看到实现类可以重写 default 方法（channelName）来提供更友好的展示名。
 *
 * 【阅读顺序】
 * pay 方法 -> channelName 重写。
 *
 * 【观察点】
 * pay 返回的是 Payment.PayResult，调用方拿到后直接打印即可，不需要知道内部逻辑。
 */
public class AlipayPayment implements Payment {

    @Override
    public PayResult pay(String orderNo, long amountInCents) {
        // 实现类自己也要校验：接口只规定「签名」，不保证调用方一定传入合法参数
        if (orderNo == null || orderNo.isBlank()) {
            return new Payment.PayResult("Alipay", String.valueOf(orderNo), amountInCents, false, "订单号不能为空");
        }
        if (amountInCents <= 0) {
            return new Payment.PayResult("Alipay", orderNo, amountInCents, false, "金额必须大于 0");
        }
        // 真实项目这里会调用支付宝 SDK / HTTP 接口，示例里只返回一个模拟结果
        return new Payment.PayResult("Alipay", orderNo, amountInCents, true, "已生成支付二维码，等待用户扫码");
    }

    /**
     * 重写 default 方法：调用 channelName() 时会返回中文名而不是类名。
     * default 方法不是 final 的，所以实现类可以覆盖。
     */
    @Override
    public String channelName() {
        return "支付宝";
    }
}
