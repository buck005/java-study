package com.javastudy.stage09.common;

/**
 * 业务异常：表示「代码逻辑上预期内的失败」，例如库存不足、token 无效、Redis 不可用。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>用「抛异常」代替「层层返回 false / errorCode」，让 Controller 的 happy path 保持干净。</li>
 *   <li>让异常自带 {@code code}，由 {@link GlobalExceptionHandler} 统一翻译成 JSON + HTTP 状态码。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code common/Result} → 2. 本类 → 3. {@code common/GlobalExceptionHandler}</li>
 *   <li>→ 4. {@code cache/UserCacheService}、{@code lock/RedisLockService}、{@code controller/*} 里的抛出点</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>继承 {@link RuntimeException}（非受检）：业务代码不必在每个方法签名上写 throws，
 *       也不会因为「忘了 catch」而编译不过。</li>
 *   <li>{@code code} 默认 400。像「Redis 挂了」这种不是用户输入问题的情况，用 503 更准确
 *       （前端/网关看到 5xx 才知道该重试或降级，而不是弹「参数错误」）。</li>
 *   <li>不要用它包装所有 Exception：真正的程序 bug（空指针、SQL 语法错）应该继续往外抛，
 *       最后被 500 分支接住并打完整堆栈，否则线上问题会被「业务异常」掩盖。</li>
 * </ul>
 */
public class BizException extends RuntimeException {

    /** 既作为响应体里的 code，也作为 HTTP 状态码（必须是合法的 4xx/5xx） */
    private final int code;

    /** 最常用的情况：客户端参数/状态不对 */
    public BizException(String message) {
        this(400, message);
    }

    public BizException(int code, String message) {
        // 不调用 fillInStackTrace 之类的优化：本阶段异常不频繁，保留堆栈便于排查
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
