package com.javastudy.stage08.common;

/**
 * 统一响应体：所有接口都返回 {code, message, data} 三件套。
 *
 * 【本节目标】
 * 1. 明白统一响应结构给前端带来什么（一次拦截器判断，业务代码只关心 data）。
 * 2. 会用静态工厂方法 ok/fail 代替到处 new，避免各接口自己拼字段、拼错字段名。
 * 3. 分清"HTTP 状态码"和"业务 code"两个维度。
 *
 * 【阅读顺序】
 * 字段 -> 无参构造 -> ok() -> fail(ErrorCode) -> fail(int, String) -> getter/setter。
 *
 * 【观察点】
 * - data 是泛型 T：调用方拿到的就是强类型，编译器替你把关，不用强转 Object。
 *   前端对照：`interface Result<T> { code: number; message: string; data: T }`。
 * - 必须保留无参构造 + 全部 getter/setter：Jackson 序列化靠 getter 取名（getCode -> "code"），
 *   反序列化靠 setter/无参构造。去掉 getter 会序列化出空对象 {}，这是最常见的灵异现象。
 * - 成功的响应里 data 可以为 null（比如删除接口），前端要允许 data === null。
 * - 本类刻意不继承任何框架类：它是最纯粹的传输契约，换 Web 框架也不用改。
 */
public class Result<T> {

    /** 0 = 成功，其它值见 ErrorCode */
    private int code;

    /** 给人看的提示文案，前端可以直接 toast */
    private String message;

    /** 真正的业务数据，失败时通常为 null */
    private T data;

    /** Jackson 反序列化时需要无参构造（本工程只在测试里反序列化，但保留它是好习惯） */
    public Result() {
    }

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /**
     * 成功并携带数据。
     * <p>
     * 泛型方法里的 {@code <T>} 写在返回值前面，表示"这个方法自己决定 T 是什么"，
     * 由调用处的参数类型推导出来：Result.ok(user) 得到 Result&lt;User&gt;。
     */
    public static <T> Result<T> ok(T data) {
        return new Result<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), data);
    }

    /** 成功且没有数据（删除接口、健康检查用） */
    public static <T> Result<T> ok() {
        return ok(null);
    }

    /** 失败：使用 ErrorCode 自带的默认文案 */
    public static <T> Result<T> fail(ErrorCode errorCode) {
        return new Result<>(errorCode.getCode(), errorCode.getMessage(), null);
    }

    /**
     * 失败：使用 ErrorCode 的 code + 自定义文案。
     * 典型用法：new BizException(ErrorCode.NOT_FOUND, "用户不存在: id=42")
     */
    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return new Result<>(errorCode.getCode(), message, null);
    }

    /** 失败：完全自定义 code（拦截器返回 401 这类不在枚举里的场景用） */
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
}
