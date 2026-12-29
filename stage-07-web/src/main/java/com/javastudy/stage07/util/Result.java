package com.javastudy.stage07.util;

/**
 * 统一响应体：所有接口都返回 {code, message, data} 这三个字段。
 *
 * 【本节目标】
 * 1. 明白「统一响应结构」到底解决了前端什么问题。
 * 2. 学会用静态工厂方法（ok/fail）代替到处 new，避免每个接口自己拼字段。
 * 3. 想清楚 HTTP 状态码与业务 code 的关系——这是团队约定，不是技术限制。
 *
 * 【阅读顺序】
 * 字段 -> 构造方法 -> ok/fail -> getter/setter（Jackson 靠 getter 输出 JSON）。
 *
 * 【观察点】
 * - 本项目的约定：code = 0 表示成功；失败时 code 直接复用 HTTP 状态码（400/404/500）。
 *   好处是前端只需 `if (res.code !== 0) throw ...` 一次判断，排查时又能对上状态码。
 * - 为什么不仅要 HTTP 状态码，还要业务 code？因为一个 400 背后可能有十几种业务原因
 *   （参数缺、参数格式错、库存不足……），message 是给人看的，code 是给程序判断的。
 *   更严谨的做法是维护一份错误码表（如 10001 = 用户不存在），阶段 8 会结合全局异常做。
 * - data 用泛型而不是 Object：调用方能拿到强类型，编译器帮你检查，不需要强转。
 *
 * 对照前端：这相当于 axios 响应拦截器里统一解包的那层结构。
 * 没有它的时候，前端每个接口都要写 res.data.data.list 这种瞎猜路径的代码；
 * 有了它，拦截器里判断一次 code，业务代码只关心 data。
 */
public class Result<T> {

    /** 0 = 业务成功；失败时与 HTTP 状态码保持一致（400/404/500） */
    private int code;

    /** 给人看的提示文案，前端可以直接 toast */
    private String message;

    /** 真正的业务数据，失败时通常为 null */
    private T data;

    /** 无参构造：Jackson 反序列化（服务端一般只序列化，但保留它方便测试里来回转换） */
    public Result() {
    }

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /**
     * 成功响应。
     * 泛型方法写在静态方法上，这样 Result.ok(user) 能自动推断成 Result<User>，
     * 而不是退化成 Result<Object> 让调用方强转。
     */
    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "ok", data);
    }

    /**
     * 失败响应。
     * 注意这里返回 Result<T>，T 由调用处上下文推断；写成 Result<Object> 会让
     * `Result<User> r = Result.fail(400, "x")` 编译不过，泛型方法更灵活。
     */
    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    @Override
    public String toString() {
        return "Result{code=" + code + ", message='" + message + "', data=" + data + '}';
    }
}
