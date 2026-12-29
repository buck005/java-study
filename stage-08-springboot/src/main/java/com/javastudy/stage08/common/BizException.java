package com.javastudy.stage08.common;

/**
 * 业务异常：service 层发现问题时，用"抛异常"代替"返回错误码"。
 *
 * 【本节目标】
 * 1. 理解为什么业务异常要继承 RuntimeException，而不是 Exception。
 * 2. 理解"抛异常 + 全局异常处理器"这套组合，比"每层都返回 Result 并层层判断"好在哪。
 *
 * 【阅读顺序】
 * 字段 -> 两个构造方法 -> getErrorCode。
 *
 * 【观察点】
 * - ★ 为什么是 RuntimeException（运行时异常 / 非受检异常）？
 *   (1) 不用在方法签名上写 throws，也不用每层 try-catch 或再往上抛，业务代码干净；
 *       service 抛、controller 不感知、GlobalExceptionHandler 统一接住。
 *   (2) Spring 的声明式事务默认只对 RuntimeException 和 Error 回滚。
 *       如果定义成受检异常 Exception，rollbackFor 不显式配置的话，异常抛出后事务照样提交，
 *       数据只改了一半 —— 这是线上非常经典的事故。
 *   (3) 语义上，"用户名重复"不是调用方能在本地恢复的意外情况，而是业务规则拒绝，属于不可恢复。
 * - 为什么带 ErrorCode 而不是只带字符串？
 *   全局处理器需要根据 code 决定 HTTP 状态码（40401 -> 404，其它 -> 400）和返回体；
 *   只带字符串就退化成"靠文案匹配"，一改文案逻辑就崩。
 * - 前端对照：相当于 `throw new BizError(code, message)`，然后由一个全局错误中间件统一转成响应。
 * - 注意：异常对象不要用来做流程控制的高频分支（构造异常要抓栈，代价不低）。
 *   真正的高频分支（比如"查询无结果但业务正常"）应该用 Optional 或返回 null 来表达。
 */
public class BizException extends RuntimeException {

    /** 业务错误码：全局异常处理器靠它决定响应体里的 code 与 HTTP 状态 */
    private final ErrorCode errorCode;

    /**
     * 使用 ErrorCode 的默认文案。
     * 例：throw new BizException(ErrorCode.NOT_FOUND);
     */
    public BizException(ErrorCode errorCode) {
        // 把枚举里的文案交给父类，这样 e.getMessage() 也能拿到可读信息
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    /**
     * 使用自定义文案（更具体，方便定位）。
     * 例：throw new BizException(ErrorCode.PARAM_ERROR, "用户名已存在: " + name);
     */
    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
