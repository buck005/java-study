package com.javastudy.stage02.polymorphism;

/**
 * 【本节目标】
 * 1. 用接口定义「支付」这件事的契约：调用方只依赖 Payment，不关心具体是支付宝还是微信。
 * 2. 掌握接口的三个特性：抽象方法（必须实现）、default 方法（可选重写）、static 方法（只能通过接口名调用）。
 * 3. 理解 Java 接口与 TS interface 的关键差别：Java 接口可以有方法体，但不能有实例字段。
 *
 * 【阅读顺序】
 * 先读常量与抽象方法 pay（唯一必须实现的）-> default 方法 -> static 方法 -> 末尾的 PayResult 记录类。
 *
 * 【观察点】
 * 实现类只实现了 pay()，但调用方照样能调 channelName()、supportRefund()，因为接口提供了默认实现。
 */
public interface Payment {

    // 接口里的字段隐式是 public static final（常量），不能写实例字段。
    // 这一点和 TS 的 interface 一样（TS 也不能有字段实现），但 Java 接口多了方法体能力。
    String CURRENCY = "CNY";

    /**
     * 唯一的抽象方法：所有支付渠道必须自己实现。
     * 金额用 long 表示「分」而不是 double 表示「元」，避免浮点误差（阶段 3 会用 BigDecimal 再讲一遍）。
     */
    PayResult pay(String orderNo, long amountInCents);

    /**
     * default 方法（JDK 8+）：接口可以提供默认实现，实现类不强制重写。
     * 它的历史意义：让老接口能新增方法而不破坏已有的实现类（JDK 8 给 Collection 加 stream() 就靠它）。
     */
    default String channelName() {
        return getClass().getSimpleName();
    }

    /**
     * 默认支持退款，个别渠道可以重写返回 false。
     * 注意 default 方法不是「抽象方法」，所以一个接口可以只有 default 方法（虽然没什么意义）。
     */
    default boolean supportRefund() {
        return true;
    }

    /**
     * static 方法（JDK 8+）：属于接口本身，必须用 Payment.formatAmount(...) 调用，
     * 不会被实现类继承，也不会出现在实现类的实例上。适合放「和接口相关但与实例无关」的工具方法。
     */
    static String formatAmount(long cents) {
        return String.format("%.2f %s", cents / 100.0, CURRENCY);
    }

    /**
     * 嵌套 record（JDK 16+ 正式）：接口里的嵌套类型隐式 public static，适合定义「这个接口专用的返回值」。
     * 单独建一个 PayResult.java 也行，但只有支付在用，内聚在接口里更好找。
     */
    record PayResult(String channel, String orderNo, long amountInCents, boolean success, String message) {

        @Override
        public String toString() {
            return String.format("[%s] 订单 %s 金额 %s 结果=%s 说明=%s",
                    channel,
                    orderNo,
                    Payment.formatAmount(amountInCents),
                    success ? "成功" : "失败",
                    message);
        }
    }
}
