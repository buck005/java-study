package com.javastudy.stage07;

import com.javastudy.stage07.filter.CorsFilter;
import com.javastudy.stage07.filter.LogFilter;
import com.javastudy.stage07.listener.AppLifecycleListener;
import com.javastudy.stage07.practice.Stage07Practice;
import com.javastudy.stage07.servlet.HelloServlet;
import com.javastudy.stage07.servlet.UserServlet;

import jakarta.servlet.Filter;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.core.StandardContext;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;

import java.io.File;
import java.time.LocalDateTime;

/**
 * 阶段 7 入口：手动创建内嵌 Tomcat，注册 Servlet / Filter / Listener，然后阻塞等待请求。
 *
 * 【本节目标】
 * 1. 亲手把「容器 + 组件」拼起来，看清 Web 服务器到底做了什么。
 * 2. 理解 Tomcat 的生命周期：new -> setPort/getConnector -> 注册组件 -> start -> await -> stop/destroy。
 * 3. 明白 Spring Boot 的「内嵌容器 + 自动配置」其实就是在替你做这一大段手工代码。
 *
 * 【阅读顺序】
 * main -> buildTomcat（端口、Connector、Context、组件注册）-> registerFilter -> printApis。
 * 启动后先看控制台的组件初始化日志，再用 curl 打接口，最后回到代码对照日志。
 *
 * 【观察点】
 * - 不调用 tomcat.getConnector() 的话，Tomcat 只会启动 Server/Service 但不会创建 Connector，8080 根本不监听，
 *   表现为「启动成功但没有端口」——这是内嵌 Tomcat 最经典的坑。
 * - addWebapp 与 addContext 的区别：
 *   addContext 只建一个空的 Context，不处理 WEB-INF/web.xml，也不会扫描 @WebServlet 注解，最轻量；
 *   addWebapp 会走完整的 Web 应用启动流程（解析 web.xml、扫描注解、注册默认 Servlet），
 *   所以它要求 docBase 是个真实目录。本项目用 addWebapp，是为了让「标准 Web 应用」的味道更足；
 *   两者都返回 Context，Servlet/Filter 的注册方式是相同的。
 * - 组件注册顺序不代表执行顺序：Filter 的执行顺序由 FilterMap 的注册顺序决定（洋葱模型，先进后出）。
 * - Listener 通过 StandardContext#addApplicationLifecycleListener 直接给「实例」注册（等价于 web.xml 的 <listener>），
 *   若是写在 web.xml 里则要给「类名」：那时容器会用无参构造反射创建它，
 *   所以 ServletContextListener 必须有一个 public 无参构造，否则启动时直接报 InstantiationException。
 * - await() 会让主线程阻塞，否则 main 一结束 JVM 就退出了（容器线程都是守护线程的话更明显）。
 *
 * 对照前端：
 * - 这段代码 ≈ Node 里的 const app = express(); app.use(...); app.get(...); app.listen(8080)。
 * - Servlet 注册 ≈ 路由注册；Filter 注册 ≈ app.use 中间件；Listener ≈ 启动时的初始化函数。
 * - 最大差别：Node 只有一个进程一个线程靠事件循环，Tomcat 是「一个 Servlet 实例 + 线程池」并发处理请求。
 */
public class Main {

    /** 监听端口。被占用时看控制台提示，或直接改这里 */
    private static final int PORT = 8080;

    public static void main(String[] args) throws Exception {

        // 支持「只跑练习代码、不启动服务」：java -cp ... com.javastudy.stage07.Main practice
        // 这样你不装依赖、不占端口也能验证分页与校验逻辑
        if (args.length > 0 && ("practice".equalsIgnoreCase(args[0]) || "--practice".equalsIgnoreCase(args[0]))) {
            Stage07Practice.runSelfCheck();
            return;
        }

        Tomcat tomcat = buildTomcat();

        try {
            // 真正启动：先启动 Server -> Service -> Connector/Engine/Host -> Context，
            // Context 启动时会依次回调 Listener.contextInitialized、各 Servlet.init
            tomcat.start();
        } catch (LifecycleException e) {
            // 端口被占用时异常链里通常是 java.net.BindException: Address already in use
            System.err.println();
            System.err.println("============================================================");
            System.err.println(" 启动失败：端口 " + PORT + " 可能已被占用（或被系统策略拦截）");
            System.err.println("============================================================");
            System.err.println(" 排查与处理：");
            System.err.println("   1) 看谁占了端口：lsof -nP -iTCP:" + PORT + " -sTCP:LISTEN");
            System.err.println("   2) 结束进程：    kill -9 <PID>");
            System.err.println("   3) 或修改本文件顶部的 PORT 常量换一个端口");
            System.err.println(" 原始异常：");
            e.printStackTrace();
            // start 失败可能残留部分线程，destroy 一次并退出，避免进程卡住不退
            try {
                tomcat.destroy();
            } catch (LifecycleException ignored) {
                // 销毁阶段再出错就没必要处理了
            }
            System.exit(1);
        }

        // Ctrl+C 只会结束 JVM，不会走 Tomcat 的优雅停机，Listener.contextDestroyed 就不会打印。
        // 注册一个 shutdown hook 主动 stop/destroy，才能看到完整的「销毁」日志链——这也是生产环境优雅停机的原理。
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println();
            System.out.println("[Main] 收到停机信号，开始优雅停机（stop -> destroy）");
            try {
                tomcat.stop();
                tomcat.destroy();
            } catch (LifecycleException e) {
                System.err.println("[Main] 停机过程中出现异常：" + e.getMessage());
            }
        }, "tomcat-shutdown-hook"));

        printApis();

        // 阻塞主线程，等待停机信号；不写这句 main 结束后 JVM 会立刻退出
        tomcat.getServer().await();
    }

    /**
     * 组装 Tomcat 与所有 Web 组件。
     * 顺序很重要：Listener 必须在 start 之前注册，Servlet/Filter 也必须在 Context 启动前挂上去。
     */
    private static Tomcat buildTomcat() {
        // 把 Tomcat 的工作目录（临时文件、work 目录）放到系统临时目录，避免污染源码目录
        File baseDir = new File(System.getProperty("java.io.tmpdir"), "java-study-stage07/tomcat");
        File docBase = new File(baseDir, "webapp");
        if (!docBase.exists() && !docBase.mkdirs()) {
            throw new IllegalStateException("无法创建 webapp 目录：" + docBase.getAbsolutePath());
        }

        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(baseDir.getAbsolutePath());

        // 1) 端口
        tomcat.setPort(PORT);

        // 2) 创建并绑定 Connector（HTTP/1.1）。不调用这一行，端口不会被监听
        tomcat.getConnector();

        // 3) 建 Context（一个 Context 就是一个 Web 应用，对应 URL 里的第一段路径；"" 表示根路径）
        Context context = tomcat.addWebapp("", docBase.getAbsolutePath());

        // 4) Listener：应用级回调，负责初始化「假数据库」。
        //    注意这里必须转成 StandardContext：addApplicationLifecycleListener 只在这个实现类上公开，
        //    Context 接口只提供了 get/setApplicationLifecycleListeners(Object[])。
        //    （tomcat.addWebapp 返回的实际类型就是 StandardContext，强转是安全的。）
        //    另一种写法是 context.setApplicationLifecycleListeners(new Object[]{ new AppLifecycleListener() })，
        //    但那是「覆盖」而不是「追加」，注册多个 Listener 时容易把前面的冲掉。
        StandardContext standardContext = (StandardContext) context;
        standardContext.addApplicationLifecycleListener(new AppLifecycleListener());

        // 5) Servlet：Tomcat.addServlet 等价于 web.xml 里的 <servlet>，addServletMappingDecoded 等价于 <servlet-mapping>
        Tomcat.addServlet(context, "helloServlet", new HelloServlet());
        context.addServletMappingDecoded("/hello", "helloServlet");

        Tomcat.addServlet(context, "userServlet", new UserServlet());
        // 精确映射：只匹配 /api/users（此时 getPathInfo() 为 null）
        context.addServletMappingDecoded("/api/users", "userServlet");
        // 通配映射：匹配 /api/users/1、/api/users/2 ……（此时 getPathInfo() 为 "/1"）
        context.addServletMappingDecoded("/api/users/*", "userServlet");

        // 6) Filter：先注册日志，再注册跨域。
        // 两个 Filter 都映射 /*，执行顺序 = 注册顺序：LogFilter 在外层，CorsFilter 在内层
        registerFilter(context, "logFilter", new LogFilter(), "/*");
        registerFilter(context, "corsFilter", new CorsFilter(), "/*");

        return tomcat;
    }

    /**
     * 用代码注册 Filter：一个 FilterDef（过滤器定义）+ 一个 FilterMap（URL 映射），
     * 对应 web.xml 里的 <filter> 与 <filter-mapping>。
     * 注意：直接 new 出来的 Filter 实例由我们自己创建，所以 init() 里的 FilterConfig 由容器补上。
     */
    private static void registerFilter(Context context, String filterName, Filter filter, String... urlPatterns) {
        FilterDef filterDef = new FilterDef();
        filterDef.setFilterName(filterName);
        filterDef.setFilter(filter);
        context.addFilterDef(filterDef);

        FilterMap filterMap = new FilterMap();
        filterMap.setFilterName(filterName);
        for (String pattern : urlPatterns) {
            filterMap.addURLPattern(pattern);
        }
        context.addFilterMap(filterMap);
    }

    /** 启动成功后打印所有可用接口的 curl 示例，方便直接复制到终端验证 */
    private static void printApis() {
        System.out.println("""
                
                ============================================================
                 阶段 7 服务已启动：http://localhost:8080    （Ctrl+C 停止）
                ============================================================
                 1) 生命周期演示（返回 HTML，浏览器直接打开也行）
                    curl -i http://localhost:8080/hello

                 2) 用户列表
                    curl -i http://localhost:8080/api/users

                 3) 查单个用户
                    curl -i http://localhost:8080/api/users/1

                 4) 新建用户（-H 声明 JSON，-d 传请求体）
                    curl -i -X POST http://localhost:8080/api/users \\
                      -H "Content-Type: application/json" \\
                      -d '{"name":"赵六","email":"zhaoliu@example.com","age":26}'

                 5) 更新用户（PUT，id 必须在 URL 上）
                    curl -i -X PUT http://localhost:8080/api/users/2 \\
                      -H "Content-Type: application/json" \\
                      -d '{"name":"李四（已改名）","age":31}'

                 6) 删除用户
                    curl -i -X DELETE http://localhost:8080/api/users/3

                 7) 模拟浏览器的 CORS 预检（OPTIONS 请求，不会进入业务代码）
                    curl -i -X OPTIONS http://localhost:8080/api/users \\
                      -H "Origin: http://localhost:5173" \\
                      -H "Access-Control-Request-Method: POST" \\
                      -H "Access-Control-Request-Headers: Content-Type"

                 8) 观察错误响应（404 / 400）
                    curl -i http://localhost:8080/api/users/999
                    curl -i http://localhost:8080/api/users/abc

                 不启动服务、只验证练习代码：
                    java -cp <同上 classpath> com.javastudy.stage07.Main practice

                 按 Ctrl+C 停止。
                ============================================================
                """);
        System.out.printf("[Main] 启动完成时间=%s 端口=%d%n", LocalDateTime.now(), PORT);
    }
}
