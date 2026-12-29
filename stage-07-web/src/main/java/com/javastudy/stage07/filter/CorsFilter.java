package com.javastudy.stage07.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * 跨域（CORS）过滤器：给响应加 Access-Control-* 头，并直接处理浏览器的 OPTIONS 预检请求。
 *
 * 【本节目标】
 * 1. 搞清浏览器什么时候会「先发一个 OPTIONS」——这叫预检（preflight），不是你的接口写错了。
 * 2. 知道各个 Access-Control-* 头的作用，以及 `Access-Control-Allow-Origin: *` 的限制。
 * 3. 理解为什么必须在 Filter 里做：预检请求根本不该进入业务代码，也不该被鉴权拦截。
 *
 * 【阅读顺序】
 * doFilter 从上往下读，先看「加响应头」，再看「OPTIONS 直接返回」。
 *
 * 【观察点】
 * - 只有「非简单请求」才会预检：方法是 PUT/DELETE/PATCH，或带了 Content-Type: application/json，
 *   或带了自定义头（如 Authorization）。所以前端 POST JSON + 自定义 token 头，一定会触发 OPTIONS。
 * - 预检请求不带 Cookie、不带业务参数，只问「我能不能这么发」；服务端必须回 2xx（这里是 204）且带允许的头，
 *   浏览器才会发真正的请求。少一个头，浏览器就在控制台报 CORS 错，而网络面板里那个真实请求根本不会出现。
 * - 为什么带 Cookie 时不能写 `Access-Control-Allow-Origin: *`：
 *   规范规定 Allow-Credentials: true 与 Origin: * 互斥，浏览器会直接拒绝，并报
 *   "The value of the 'Access-Control-Allow-Origin' header in the response must not be the wildcard '*' ..."。
 *   正确做法是把请求的 Origin 原样回显（本类做法），并且服务端只允许白名单里的域名。
 * - Vary: Origin 是给 CDN/代理缓存看的：同一个 URL 对不同 Origin 返回不同的 CORS 头，不能混着缓存。
 * - 这里回显任意 Origin 只是教学简化，生产环境必须做白名单校验，否则等于对全网开放接口。
 *
 * 对照前端：
 * - 开发环境常用 vite 的 server.proxy 绕过跨域（同源代理不发预检），生产环境靠 Nginx 同域部署或网关加 CORS 头。
 * - 本 Filter ≈ Express 里 app.use(cors({ origin, credentials: true }))。
 */
public class CorsFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String origin = req.getHeader("Origin");

        // 只有跨域请求才带 Origin 头；同源请求（浏览器直接打开 http://localhost:8080）没有这个头
        if (origin != null && !origin.isEmpty()) {
            // 回显 Origin 而不是写 *，这样 Allow-Credentials: true 才生效（带 Cookie 的跨域必须这么写）
            resp.setHeader("Access-Control-Allow-Origin", origin);
            resp.setHeader("Access-Control-Allow-Credentials", "true");
            // 告诉缓存：响应内容随 Origin 变化，别混着缓存
            resp.setHeader("Vary", "Origin");
        }

        // 允许的方法。注意 OPTIONS 一定要在列表里，否则预检本身就过不了
        resp.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");

        // 允许的请求头：优先回显浏览器声明要用的头，兼容前端自定义头（如 token）
        String requestedHeaders = req.getHeader("Access-Control-Request-Headers");
        if (requestedHeaders == null || requestedHeaders.isEmpty()) {
            resp.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Requested-With");
        } else {
            resp.setHeader("Access-Control-Allow-Headers", requestedHeaders);
        }

        // 默认前端只能读到 6 个「安全响应头」，要读取自定义头（如 X-Trace-Id）必须显式 Expose
        resp.setHeader("Access-Control-Expose-Headers", "X-Trace-Id");

        // 预检结果缓存 1 小时，减少 OPTIONS 次数（浏览器有上限，Chrome 现在最多 2 小时）
        resp.setHeader("Access-Control-Max-Age", "3600");

        // 预检请求到此为止：直接 204 返回，不进入业务代码。
        // 如果这里放行，业务代码很可能因为「OPTIONS 没带 token」直接返回 401，预检失败 -> 真正的请求发不出去。
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }

        // 非预检请求正常放行
        chain.doFilter(request, response);
    }

    // init / destroy 用的是 Filter 接口的 default 实现，没有资源要初始化，所以不重写。
}
