package com.javastudy.stage08.common;

/**
 * 错误码枚举：把"业务错误"从散落的魔法数字变成有名字的常量。
 *
 * 【本节目标】
 * 1. 理解 code 与 message 的分工：code 给程序判断，message 给人看。
 * 2. 理解枚举为什么比 int 常量/字符串更好用（类型安全、可遍历、可携带更多字段）。
 *
 * 【阅读顺序】
 * 常量定义 -> 字段 -> 构造方法 -> getter。
 *
 * 【观察点】
 * - code 的编码规则是团队约定，不是技术限制。本项目采用"HTTP 状态码 + 序号"：
 *   40001 = 400（参数错误）+ 01，40401 = 404（找不到）+ 01，50000 = 500 兜底。
 *   好处是排查日志时一眼能对上是哪类问题，前端也能按前缀做统一处理。
 * - 枚举的构造方法只能是 private（写不写 private 都隐式私有），因为枚举实例由 JVM 保证唯一，
 *   不允许外部 new。
 * - 前端对照：这等价于 TS 里的 `enum ErrorCode { SUCCESS = 0, PARAM_ERROR = 40001 }`，
 *   再配一张 `Record<ErrorCode, string>` 的文案表。
 */
public enum ErrorCode {

    /** 业务成功。注意：HTTP 也可能返回 200，但业务 code 用 0 是行业通用约定 */
    SUCCESS(0, "成功"),

    /** 参数校验不通过：字段为空、格式错、越界、请求体不是合法 JSON */
    PARAM_ERROR(40001, "参数校验失败"),

    /** 资源不存在：按 id 查不到、按 id 更新/删除时记录已被别人删掉 */
    NOT_FOUND(40401, "资源不存在"),

    /** 不可预期的服务端异常：空指针、数据库连不上、第三方超时……都不应该把细节抛给前端 */
    SERVER_ERROR(50000, "服务器内部错误");

    /** 业务错误码，前端据此决定弹什么提示 */
    private final int code;

    /** 默认提示文案，可以在构造 BizException 时覆盖成更具体的描述 */
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
