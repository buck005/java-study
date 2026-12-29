package com.javastudy.stage02.enums;

/**
 * 【本节目标】
 * 1. 理解 enum 的本质：它是一个类，常量是它的单例实例，可以直接带字段、方法、构造器。
 * 2. 学会给枚举加业务码 code 与描述 desc，并提供「按业务码查找」的静态方法（valueOf 只认名字）。
 * 3. 把状态流转规则写进枚举本身，避免状态机的 if-else 散落在 Service 里。
 *
 * 【阅读顺序】
 * 常量列表（看 code/desc）-> 构造器 -> getter -> ofCode / ofNameOrNull -> canTransitTo（状态机）。
 *
 * 【观察点】
 * 枚举常量之间用逗号分隔，最后一个是分号；分号后面才能写字段和方法，这个语法细节很容易写错。
 */
public enum OrderStatus {

    // 每个常量都是 OrderStatus 的一个实例，括号里的参数会传给下面的构造器
    CREATED(10, "已创建"),
    PAID(20, "已支付"),
    SHIPPED(30, "已发货"),
    COMPLETED(40, "已完成"),
    CANCELLED(90, "已取消");

    // 枚举字段建议用 final：常量创建后不应该再改
    private final int code;
    private final String desc;

    /**
     * 枚举的构造器隐式是 private（写 public 会编译报错），因为外部不能 new 枚举。
     * 这也是枚举「天然单例」的原因：实例只能由枚举自己创建。
     */
    OrderStatus(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public int getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    /**
     * 按业务码查找。数据库里存的是 int code（节约空间、稳定），
     * 但 Java 代码里应该用枚举，所以需要一个「code -> 枚举」的转换入口。
     * 找不到时抛异常而不是返回 null：让非法数据尽早暴露。
     */
    public static OrderStatus ofCode(int code) {
        for (OrderStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知订单状态 code：" + code);
    }

    /**
     * 按名字查找，大小写不敏感，找不到返回 null。
     * 为什么不直接用 valueOf("paid")？因为 valueOf 区分大小写且找不到会抛 IllegalArgumentException，
     * 前端传参这种「不可信输入」场景更适合返回 null 让调用方自行决定策略。
     */
    public static OrderStatus ofNameOrNull(String name) {
        if (name == null) {
            return null;
        }
        for (OrderStatus status : values()) {
            if (status.name().equalsIgnoreCase(name)) {
                return status;
            }
        }
        return null;
    }

    /**
     * 状态机：当前状态能否流转到目标状态。
     * switch 表达式覆盖了全部常量（没有 default），所以编译器能保证穷尽性 —— 以后新增状态会直接编译报错，
     * 逼你回来补规则，而不是留下一个静默的错误分支。
     */
    public boolean canTransitTo(OrderStatus next) {
        if (next == null) {
            throw new IllegalArgumentException("目标状态不能为 null");
        }
        return switch (this) {
            case CREATED -> next == PAID || next == CANCELLED;
            case PAID -> next == SHIPPED || next == CANCELLED;
            case SHIPPED -> next == COMPLETED;
            case COMPLETED, CANCELLED -> false; // 终态不允许再流转
        };
    }

    /**
     * 覆盖 toString 让日志更好读（注意 valueOf 用的是 name()，不受 toString 影响）。
     */
    @Override
    public String toString() {
        return desc + "(" + code + ")";
    }
}
