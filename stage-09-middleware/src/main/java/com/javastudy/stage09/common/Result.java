package com.javastudy.stage09.common;

/**
 * 统一响应体 {@code {code, message, data}}。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>让所有接口（成功/失败/被限流/被拒绝）都返回同一种 JSON 结构，前端只写一个解析函数。</li>
 *   <li>理解 {@code code = 0} 表示成功、非 0 表示失败的约定（和阶段 7 的 Result 保持一致）。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>本类 → 2. {@code common/BizException}（业务异常带 code）</li>
 *   <li>→ 3. {@code common/GlobalExceptionHandler}（把异常翻译成本结构）</li>
 *   <li>→ 4. 任意 Controller（返回 {@code Result.ok(...)}）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>HTTP 状态码仍然要语义化（401/403/429/503），不要「HTTP 200 里套一个 code=500」：
 *       网关、监控、axios 拦截器都靠状态码判断。</li>
 *   <li>{@code data} 用泛型，避免每个接口各定义一个 xxxResponse 外壳。</li>
 *   <li>需要无参构造 + getter 才能被 Jackson 序列化（本项目只序列化不反序列化，但保持习惯）。</li>
 * </ul>
 */
public class Result<T> {

    /** 0 = 成功；非 0 = 失败，通常和 HTTP 状态码对齐（400/401/403/404/429/500/503） */
    private int code;

    /** 可直接展示给用户的文案；技术细节（堆栈）只进日志，不进响应 */
    private String message;

    /** 业务数据，失败时为 null */
    private T data;

    public Result() {
    }

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /** 成功且带数据 */
    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "ok", data);
    }

    /** 成功且无数据（例如删除操作） */
    public static <T> Result<T> ok() {
        return new Result<>(0, "ok", null);
    }

    /** 失败：code 既写进 JSON，也被上层用来当 HTTP 状态码 */
    public static <T> Result<T> error(int code, String message) {
        return new Result<>(code, message, null);
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }
}
