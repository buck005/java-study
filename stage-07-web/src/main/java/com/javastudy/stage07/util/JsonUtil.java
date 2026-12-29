package com.javastudy.stage07.util;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * JSON 工具类：全局只维护一个配置好的 ObjectMapper。
 *
 * 【本节目标】
 * 1. 知道 ObjectMapper 为什么要做成单例：它内部缓存了序列化器/反射信息，new 一次很贵，
 *    而配置完成后它是线程安全的（这点和 SimpleDateFormat 完全不同，后者必须每次 new）。
 * 2. 记住 Java 时间类型必须注册 JavaTimeModule，否则直接抛异常。
 * 3. 学会把「序列化失败」变成可预期的响应，而不是让异常穿透到容器变成 HTML 错误页。
 *
 * 【阅读顺序】
 * 静态代码块里的四条配置 -> toJson -> fromJson -> mapper()（需要自定义时取原始实例）。
 *
 * 【观察点】
 * - FAIL_ON_UNKNOWN_PROPERTIES = false：前端多传字段（比如带了 id、createdAt）不至于 400，
 *   这在「前端把详情对象原样提交回来」的场景非常常见。
 * - WRITE_DATES_AS_TIMESTAMPS 关掉后，时间才会输出字符串而不是数组/数字。
 * - 序列化失败时我们返回一段合法的错误 JSON，而不是抛异常：响应已经写到一半时再抛异常，
 *   浏览器只会看到空白 + 连接被重置，排查成本极高。
 * - fromJson 把受检异常包装成 IllegalArgumentException（非受检），
 *   调用方（Servlet）只需要 catch 一种异常就能统一返回 400，不用在每个方法上写 throws JsonProcessingException。
 *
 * 对照前端：ObjectMapper 约等于 JSON.stringify / JSON.parse，
 * 区别是 JS 的 JSON.stringify 遇到函数、undefined、循环引用会静默丢弃或抛 TypeError，
 * 而 Jackson 遇到不认识的类型会明确报错——这是好事，能早点发现 DTO 定义漏了。
 */
public final class JsonUtil {

    /**
     * 单例。注意顺序：先 registerModule 再 disable 特性，配置完成后不再修改，之后多线程共享读是安全的。
     */
    private static final ObjectMapper MAPPER;

    static {
        MAPPER = new ObjectMapper();

        // 1) 支持 LocalDateTime / LocalDate / Duration 等 java.time 类型。
        //    不注册就会抛：Java 8 date/time type `java.time.LocalDateTime` not supported by default
        MAPPER.registerModule(new JavaTimeModule());

        // 2) 时间输出成字符串（ISO-8601）而不是 [2026,12,29,10,30] 这种数组。
        //    User.createdAt 上的 @JsonFormat 会进一步把格式固定成 "yyyy-MM-dd HH:mm:ss"
        MAPPER.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        // 3) 反序列化时忽略 JSON 里多出来的字段（前端多传字段不该报错）
        MAPPER.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        // 4) null 字段不输出，响应体更干净；前端取值时要记得判 undefined
        MAPPER.setSerializationInclusion(JsonInclude.Include.NON_NULL);
    }

    /** 工具类不允许被实例化（私有构造 + 直接抛错，防止反射/内部类误用） */
    private JsonUtil() {
        throw new AssertionError("JsonUtil 是工具类，不要实例化");
    }

    /** 需要自定义（例如加 @JsonView、过滤器）时取原始实例，不要另外 new 一个 */
    public static ObjectMapper mapper() {
        return MAPPER;
    }

    /**
     * 对象 -> JSON 字符串。
     * 这里不抛异常：序列化失败通常是服务端 DTO 定义问题，属于 500，
     * 与其让异常穿透到容器返回 HTML，不如返回一段前端能解析的 JSON，让错误可见。
     */
    public static String toJson(Object value) {
        if (value == null) {
            return "null";
        }
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            System.err.println("[JsonUtil] 序列化失败: " + e.getOriginalMessage());
            return "{\"code\":500,\"message\":\"响应序列化失败\",\"data\":null}";
        }
    }

    /**
     * JSON 字符串 -> 对象。
     *
     * @throws IllegalArgumentException 请求体为空或不是合法 JSON（调用方统一按 400 处理）
     */
    public static <T> T fromJson(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("请求体为空");
        }
        try {
            return MAPPER.readValue(json, type);
        } catch (JsonProcessingException e) {
            // 把 Jackson 冗长的异常信息裁一下，前端看到的是人能读懂的提示
            throw new IllegalArgumentException("不是合法的 JSON 或字段类型不匹配（" + e.getOriginalMessage() + "）", e);
        }
    }
}
