package com.javastudy.stage07.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 访问日志过滤器：记录每个请求的方法、URI、耗时、traceId。
 *
 * 【本节目标】
 * 1. 理解 Filter 的执行位置：它在 Servlet 之前执行，`chain.doFilter` 之前的代码是「请求进入」，
 *    之后的代码是「响应返回」，可以完整包住一次请求。
 * 2. 掌握 Filter 能做的三件事：改请求（编码、包装 request）、拦请求（不调 chain 直接返回）、改响应（加头、包装 response）。
 * 3. 知道 Filter 与 Spring 拦截器（HandlerInterceptor）的区别。
 *
 * 【阅读顺序】
 * init -> doFilter（重点看 chain.doFilter 前后的分界）-> destroy。
 *
 * 【观察点】
 * - traceId 用 UUID 生成，写进 request 属性供后面的 Servlet 读取，同时写进响应头 X-Trace-Id，
 *   这样前端报错时把响应头贴给你，就能在日志里定位到那一次请求。
 * - 耗时统计放在 finally 里：即使 Servlet 抛异常也能记录下来，日志不会缺行。
 * - setCharacterEncoding 必须在读参数/请求体之前调用，否则中文乱码（Tomcat 默认按 ISO-8859-1 解请求体）。
 * - 真实项目一般用 SLF4J 的 MDC 放 traceId，日志模板里写 %X{traceId} 自动带上；
 *   本阶段不引日志框架，就用 System.out 模拟，理解机制即可。
 *
 * 对照前端 / Express / Koa：
 * - Filter ≈ Koa 的 async (ctx, next) => { const start = Date.now(); await next(); log(...) }，
 *   或者 Express 的 (req, res, next) => { ...; next(); }。
 * - 差别：Filter 是 Servlet 规范定义的容器级组件，能改编码、能包装 request/response，
 *   而 Spring 拦截器（Interceptor）是 Spring MVC 层的，拿不到「原始字节流」，也不处理静态资源。
 *   一句话：Filter 更靠外（容器），Interceptor 更靠内（框架），AOP 更靠里（方法级）。
 * - 顺序：多个 Filter 按注册顺序形成「洋葱模型」，先进后出，与 Koa 中间件完全一致。
 */
public class LogFilter implements Filter {

    /** 请求序号：单例 Filter 的成员变量，必须线程安全 */
    private final AtomicLong requestSeq = new AtomicLong();

    /** request 属性名，Servlet 里用 req.getAttribute("traceId") 取 */
    public static final String ATTR_TRACE_ID = "traceId";

    /**
     * 初始化：容器启动时调用一次。
     * FilterConfig 可以拿到 filterName 与 <init-param>，等价于 Express 里创建中间件时传入的 options。
     */
    @Override
    public void init(FilterConfig filterConfig) {
        System.out.printf("[LogFilter] init 时间=%s filterName=%s%n",
                LocalDateTime.now(), filterConfig.getFilterName());
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        // Filter 拿到的是通用 ServletRequest，要拿 method/URI/header 必须强转成 HttpServletRequest。
        // 这也是为什么几乎所有的 Filter 第一行都在做这个强转。
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        // traceId 截取前 16 位足够区分一次请求，太长会把日志撑爆
        String traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);

        // 三个写入点，作用各不相同：
        // 1) request 属性：给后面的 Filter/Servlet 读（进程内传递）
        // 2) 响应头：给前端/网关读（跨进程传递）
        // 3) 日志：给运维排查用
        req.setAttribute(ATTR_TRACE_ID, traceId);
        resp.setHeader("X-Trace-Id", traceId);

        // 必须在任何 getParameter/getReader 之前设置编码
        req.setCharacterEncoding("UTF-8");
        resp.setCharacterEncoding("UTF-8");

        long seq = requestSeq.incrementAndGet();
        long startNanos = System.nanoTime();

        System.out.printf("[LogFilter] #%d --> %s %s%s traceId=%s%n",
                seq, req.getMethod(), req.getRequestURI(),
                req.getQueryString() == null ? "" : "?" + req.getQueryString(), traceId);

        try {
            // 放行：请求继续走向下一个 Filter，最后到达 Servlet。
            // 这句话之后，响应已经生成完毕，所以下面能读到最终状态码。
            chain.doFilter(request, response);
        } finally {
            long costMillis = (System.nanoTime() - startNanos) / 1_000_000;
            // resp.getStatus() 在 chain 之后才准确；异常时可能是 500 或仍是默认 200
            System.out.printf("[LogFilter] #%d <-- %s %s 状态=%d 耗时=%dms traceId=%s%n",
                    seq, req.getMethod(), req.getRequestURI(), resp.getStatus(), costMillis, traceId);
        }
    }

    /** 销毁：容器停止时调用一次 */
    @Override
    public void destroy() {
        System.out.printf("[LogFilter] destroy 共处理 %d 个请求%n", requestSeq.get());
    }
}
