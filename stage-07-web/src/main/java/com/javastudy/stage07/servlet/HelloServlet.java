package com.javastudy.stage07.servlet;

import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 最简单的 Servlet：/hello 返回一段 HTML，同时把生命周期日志打到控制台。
 *
 * 【本节目标】
 * 1. 看清 Servlet 生命周期：构造 -> init（一次）-> service（每次请求）-> destroy（一次）。
 * 2. 理解「单例多线程」：容器只 new 一个实例，所有请求共用它，
 *    所以成员变量只能放共享的、线程安全的状态，绝不能放「当前请求的数据」（比如当前登录用户）。
 * 3. 知道 service 是分发器，按 HTTP method 把请求交给 doGet/doPost/...
 *
 * 【阅读顺序】
 * init -> service -> doGet -> destroy，按方法在文件里的顺序从上往下读。
 * 启动后先看控制台：启动时只打印一次 init；每刷新一次页面打印一次 service 和 doGet；停止时打印 destroy。
 *
 * 【观察点】
 * - init 只执行一次，且在第一次请求之前，适合做昂贵的一次性初始化（读配置、建连接池）。
 * - 成员变量 visitCount 是共享状态：多个 Tomcat 工作线程会同时给它 +1，
 *   所以用 AtomicInteger 而不是 int（int++ 是「读-改-写」三步，并发下会丢计数）。
 * - 如果把当前用户放成员变量（例如 this.currentUser = ...），A 用户就会看到 B 用户的数据，
 *   这是 Servlet 时代最经典的生产事故，也是后来 Spring MVC 用方法参数 + ThreadLocal 的原因之一。
 *
 * 对照前端：
 * - Express 的 app.get('/hello', handler) 里，路由处理函数每请求执行一次，
 *   但 handler 所在模块的顶层变量同样是全局共享的——心智模型和 Servlet 成员变量完全一致。
 * - init/destroy 约等于 Node 里监听端口前后的初始化与 process.on('SIGTERM') 清理逻辑。
 */
public class HelloServlet extends HttpServlet {

    /** Servlet 规范要求：serialVersionUID 只是形式，Servlet 不会被真正序列化 */
    private static final long serialVersionUID = 1L;

    /** 共享状态示例：所有请求共享的访问计数（必须用线程安全类型） */
    private final AtomicInteger visitCount = new AtomicInteger();

    /** 初始化参数：容器启动时写入一次，之后只读，这种「只读配置」放成员变量是安全的 */
    private String servletName = "unknown";

    /**
     * 初始化：容器创建实例后调用一次。
     * 注意必须先调用 super.init(config)，否则 getServletConfig()/getServletContext() 全为 null。
     */
    @Override
    public void init(ServletConfig config) throws ServletException {
        super.init(config);
        this.servletName = config.getServletName();
        System.out.printf("[HelloServlet] init 时间=%s 线程=%s 实例=%s%n",
                LocalDateTime.now(), Thread.currentThread().getName(), this);
    }

    /**
     * 请求分发：HttpServlet 的 service 会读取 req.getMethod()，
     * GET -> doGet、POST -> doPost、PUT -> doPut、DELETE -> doDelete，
     * 没有重写的方法会返回 405（Method Not Allowed）。
     * 这里重写只是为了打印日志，然后交回父类继续分发。
     */
    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        System.out.printf("[HelloServlet] service %s %s 线程=%s%n",
                req.getMethod(), req.getRequestURI(), Thread.currentThread().getName());
        super.service(req, resp);
    }

    /**
     * 处理 GET：直接输出 HTML。
     * 关键点：先 setContentType 再 getWriter，顺序反了 charset 就不生效，中文会变成问号。
     * contentType 里的 charset=UTF-8 是让浏览器正确解码中文的关键，
     * 只写 text/html 时浏览器可能按 ISO-8859-1 解析。
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        int current = visitCount.incrementAndGet();

        resp.setStatus(HttpServletResponse.SC_OK);
        resp.setContentType("text/html;charset=UTF-8");

        String html = """
                <!DOCTYPE html>
                <html lang="zh-CN">
                <head>
                  <meta charset="UTF-8">
                  <title>阶段 7 - HelloServlet</title>
                </head>
                <body>
                  <h1>Hello, Servlet</h1>
                  <p>Servlet 实例：%s</p>
                  <p>Servlet 名称：%s</p>
                  <p>第 %d 次访问（计数是所有请求共享的，刷新页面看它一直加）</p>
                  <p>处理本次请求的线程：%s</p>
                  <p>traceId（由 LogFilter 写入 request 属性）：%s</p>
                  <hr>
                  <p>这个页面是 Java 直接拼出来的字符串，没有任何模板引擎。</p>
                  <p>对比前端：等价于 res.type('html').send(`&lt;h1&gt;Hello&lt;/h1&gt;`)。</p>
                </body>
                </html>
                """.formatted(this, servletName, current,
                Thread.currentThread().getName(), req.getAttribute("traceId"));

        // 不要在这里 close writer：容器负责结束响应，手动 close 有时会提前提交响应导致后续操作报错
        PrintWriter writer = resp.getWriter();
        writer.write(html);
        writer.flush();
    }

    /**
     * 销毁：容器停止（或应用被卸载）时调用一次，用来释放资源（关连接池、停后台线程）。
     * 注意：如果是 Ctrl+C 直接杀进程，JVM 可能来不及跑完这里——所以 Main 里注册了 shutdown hook 主动 stop。
     */
    @Override
    public void destroy() {
        System.out.printf("[HelloServlet] destroy 时间=%s 总访问次数=%d%n",
                LocalDateTime.now(), visitCount.get());
        super.destroy();
    }
}
