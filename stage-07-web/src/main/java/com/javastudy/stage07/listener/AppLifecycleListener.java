package com.javastudy.stage07.listener;

import com.javastudy.stage07.model.User;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 应用生命周期监听器：在「整个 Web 应用启动前/停止后」各执行一次。
 *
 * 【本节目标】
 * 1. 明白 Listener 监听的是「应用级事件」，不是单次请求，因此最适合做初始化/清理。
 * 2. 学会用 ServletContext 作为全局容器在组件之间共享对象（这里是「假数据库」）。
 * 3. 看清启动顺序：Listener.contextInitialized -> Servlet.init -> 接受请求 -> Servlet.destroy -> Listener.contextDestroyed。
 *
 * 【阅读顺序】
 * 常量（ServletContext 的属性名）-> contextInitialized -> contextDestroyed -> newUser 辅助方法。
 *
 * 【观察点】
 * - 这里把数据放进 ServletContext，等价于 Node 里挂在 app.locals 上：
 *   全局只有一份，所有请求都能读。它不是数据库，进程重启就没了。
 * - 存的是 Collections.synchronizedMap(...)：Servlet 是单例多线程，多个请求会同时读写这个 Map，
 *   普通 HashMap 在并发扩容时会丢数据甚至死循环（JDK 7 的经典问题，JDK 8 改为可能丢数据），
 *   所以要么用并发容器，要么在访问处自己 synchronized（UserServlet 里两件事都做了，注释有说明）。
 * - 用 LinkedHashMap 而不是 HashMap：保持插入顺序，GET /api/users 返回的列表顺序稳定，方便你对照输出。
 * - contextDestroyed 里先判空再取 ServletContext：容器异常退出时 Tomcat 可能传一个没有 context 的事件。
 *
 * 对照前端：
 * - Listener ≈ Node 应用入口里的初始化代码（连数据库、读配置）加上 process.on('SIGTERM') 的清理代码，
 *   只不过它由容器在正确的时机回调，而不是你自己写 try/finally。
 * - Spring Boot 里对应的概念是 ApplicationListener<ContextRefreshedEvent> / @PostConstruct / DisposableBean。
 */
public class AppLifecycleListener implements ServletContextListener {

    /** ServletContext 的属性名，写成常量供 UserServlet 复用，避免两边字符串写错不一致 */
    public static final String ATTR_USERS = "userStore";
    public static final String ATTR_USER_SEQ = "userSeq";
    public static final String ATTR_STARTED_AT = "startedAt";

    /**
     * 应用启动：在整个 Web 应用开始处理请求之前调用，且只调用一次。
     * 这里做三件事：建「表」、灌假数据、把「表」挂到 ServletContext 上。
     */
    @Override
    public void contextInitialized(ServletContextEvent sce) {
        ServletContext ctx = sce.getServletContext();

        // synchronizedMap 保证单个方法调用是原子的；复合操作（先查再改）仍需调用方自己加锁
        Map<Long, User> store = Collections.synchronizedMap(new LinkedHashMap<>());
        LocalDateTime now = LocalDateTime.now();

        store.put(1L, newUser(1L, "张三", "zhangsan@example.com", 28, now.minusDays(3)));
        store.put(2L, newUser(2L, "李四", "lisi@example.com", 30, now.minusDays(2)));
        store.put(3L, newUser(3L, "王五", "wangwu@example.com", 24, now.minusDays(1)));

        // 自增主键：模拟数据库的 auto_increment，从 3 开始（已有 3 条数据）
        AtomicLong seq = new AtomicLong(3L);

        ctx.setAttribute(ATTR_USERS, store);
        ctx.setAttribute(ATTR_USER_SEQ, seq);
        ctx.setAttribute(ATTR_STARTED_AT, now);

        System.out.printf("[AppLifecycleListener] contextInitialized 时间=%s 已初始化 %d 条假数据%n",
                now, store.size());
        System.out.println("[AppLifecycleListener] 这些数据放在 ServletContext（全局唯一），进程重启即丢失");
    }

    /**
     * 应用停止：在 Servlet 全部 destroy 之后调用，用来释放资源、打印收尾日志。
     * 只有「优雅停机」才会执行到这里；直接 kill -9 或断电不会。
     */
    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        ServletContext ctx = sce.getServletContext();
        if (ctx == null) {
            System.out.println("[AppLifecycleListener] contextDestroyed 时 ServletContext 已为 null，跳过清理");
            return;
        }
        System.out.printf("[AppLifecycleListener] contextDestroyed 时间=%s 应用已停止，模拟关闭连接池/清理临时文件%n",
                LocalDateTime.now());
        ctx.removeAttribute(ATTR_USERS);
        ctx.removeAttribute(ATTR_USER_SEQ);
    }

    /** 造一条假数据的辅助方法，避免三次重复的 set 代码 */
    private static User newUser(Long id, String name, String email, Integer age, LocalDateTime createdAt) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setEmail(email);
        user.setAge(age);
        user.setCreatedAt(createdAt);
        return user;
    }
}
