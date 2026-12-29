package com.javastudy.stage08.dto;

/**
 * 分页查询参数：从 URL 的 query string 绑定（?page=1&size=10&keyword=张）。
 *
 * 【本节目标】
 * 1. 理解 query 参数如何进入对象：可以逐个 @RequestParam 接收后 set 进来（UserController 的做法），
 *    也可以直接写 page(UserQuery query) 让 Spring MVC 按字段名调用 setter 自动绑定（无需任何注解）。
 * 2. 学会在服务端做"边界修正"：永远不要相信客户端传的分页参数。
 * 3. 想清楚 page 从 1 开始、offset 从 0 开始这两套坐标系的换算。
 *
 * 【阅读顺序】
 * 字段与默认值 -> normalize()（唯一需要精读的方法）-> offset() -> getter/setter。
 *
 * 【观察点】
 * - ★ 为什么不用 @RequestParam(required = false) 一个个接？
 *   参数一多，controller 方法签名就变成 (page, size, keyword, status, minAge, maxAge, sortBy, order...)。
 *   用一个对象接，参数天然分组，还能把"修正 + 换算"逻辑收进对象内部。
 *   前提：这个类必须有 public 无参构造 + setter，Spring 才能逐个赋值。
 * - ★ 一定要做边界修正：
 *     size=100000 会让数据库一次返回海量行、把内存打爆（这叫"分页攻击"）；
 *     page=0 会让 offset 变成负数，SQL 直接报错；
 *     size=-1 在 H2/MySQL 里同样是语法错误。
 *   本项目约定：page 最小 1，size 限制在 1~100，keyword 去空白并截断到 50 字符。
 * - normalize() 是"就地修改自己"的写法，必须在 count/select 之前调用一次。
 *   放在 service 第一行比放在 controller 里更稳，因为将来别的入口（定时任务、消息消费）也会查分页。
 * - 前端对照：等价于 axios 请求拦截器里统一兜底 `params.page || 1`、`Math.min(params.size, 100)`。
 */
public class UserQuery {

    /** 单页最大条数：防止客户端传 size=999999 拖垮服务 */
    public static final int MAX_SIZE = 100;

    /** 默认每页条数 */
    public static final int DEFAULT_SIZE = 10;

    /** 页码，从 1 开始（给前端看的坐标系） */
    private int page = 1;

    /** 每页条数 */
    private int size = DEFAULT_SIZE;

    /** 关键字：按用户名模糊匹配，可为空 */
    private String keyword;

    /**
     * 参数边界修正。就地修改，无返回值。
     * <p>
     * 之所以不用 setter 里做校验：Spring 绑定时 setter 会被框架调用，
     * 在 setter 里抛异常会导致错误信息很难追踪；集中在一个显式的方法里更好调试。
     */
    public void normalize() {
        if (page < 1) {
            page = 1;
        }
        if (size < 1) {
            size = DEFAULT_SIZE;
        }
        if (size > MAX_SIZE) {
            size = MAX_SIZE;
        }
        if (keyword != null) {
            keyword = keyword.trim();
            if (keyword.isEmpty()) {
                // 空串统一成 null，SQL 里的 <if> 判断只需要考虑 null 或非空
                keyword = null;
            } else if (keyword.length() > 50) {
                keyword = keyword.substring(0, 50);
            }
        }
    }

    /**
     * 换算成 SQL 的 OFFSET。
     * <p>
     * 例：page=3, size=10 -> 跳过前 20 条，取第 21~30 条。
     * 注意乘法可能溢出 int（page 极大时），所以强转 long 再窄化；这里 page 已被修正为 >= 1，
     * 且 size <= 100，正常使用不会溢出。
     */
    public int offset() {
        return (page - 1) * size;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }
}
