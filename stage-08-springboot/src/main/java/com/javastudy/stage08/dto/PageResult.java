package com.javastudy.stage08.dto;

import java.util.List;

/**
 * 分页结果包装：{total, page, size, list}。
 *
 * 【本节目标】
 * 1. 掌握泛型类的写法，理解 T 在运行时的擦除行为（为什么不能 new T[]）。
 * 2. 记住分页接口必须同时返回 total，否则前端无法渲染页码。
 *
 * 【阅读顺序】
 * 字段 -> 私有构造 -> 静态工厂 of() -> getter。
 *
 * 【观察点】
 * - 为什么 page/size 也要回传？因为服务端可能修正过它们（比如 size=999 被压到 100），
 *   前端拿到修正后的值才能正确计算总页数：总页数 = Math.ceil(total / size)。
 * - 泛型 T 在编译后会被擦除成 Object，所以不能写 new T[size]、也不能 T.class。
 *   需要运行时类型时，得显式传 Class<T> 或用反射。
 * - list 用 List<T> 而不是 T[]：数组协变会带来运行时 ArrayStoreException，集合更安全。
 * - 空结果返回 List.of()（不可变空集合）而不是 null，前端永远不用判空 list。
 * - 前端对照：`interface PageResult<T> { total: number; page: number; size: number; list: T[] }`，
 *   对应 Ant Design Table 的 pagination.total + dataSource。
 */
public class PageResult<T> {

    /** 满足条件的总记录数（不是当前页的条数） */
    private long total;

    /** 当前页码，从 1 开始（已修正过的值） */
    private int page;

    /** 每页条数（已修正过的值） */
    private int size;

    /** 当前页数据，永远不为 null */
    private List<T> list;

    /** 私有构造：强制调用方走 of()，避免漏填字段 */
    private PageResult(long total, int page, int size, List<T> list) {
        this.total = total;
        this.page = page;
        this.size = size;
        this.list = list;
    }

    /**
     * 构造分页结果。
     *
     * @param total 总记录数
     * @param page  页码
     * @param size  每页条数
     * @param list  当前页数据，传 null 会被替换成空集合
     */
    public static <T> PageResult<T> of(long total, int page, int size, List<T> list) {
        return new PageResult<>(total, page, size, list == null ? List.of() : list);
    }

    public long getTotal() {
        return total;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public List<T> getList() {
        return list;
    }
}
