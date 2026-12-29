package com.javastudy.stage07.servlet;

import com.javastudy.stage07.listener.AppLifecycleListener;
import com.javastudy.stage07.model.User;
import com.javastudy.stage07.util.JsonUtil;
import com.javastudy.stage07.util.Result;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * REST 风格的 /api/users 接口：一个 Servlet 承担了 5 个端点。
 *
 * 【本节目标】
 * 1. 手写一遍 REST 增删改查，体会「HTTP 方法 + URL 路径」如何表达操作语义。
 * 2. 学会从 pathInfo 里取路径参数（/api/users/1 里的 1），这是 Spring MVC 的 @PathVariable 底层。
 * 3. 学会用统一响应体 + 状态码表达成功/失败，而不是永远返回 200。
 * 4. 亲手感受到「手写 Servlet 有多繁琐」——这正是 Spring MVC 存在的理由。
 *
 * 【阅读顺序】
 * doGet -> doPost -> doPut -> doDelete -> 下面的辅助方法（store/seq/parseId/readBody/checkBasics/writeJson）。
 *
 * 【观察点】
 * - 路由完全靠映射：Main 里把 /api/users 与 /api/users/* 都映射到本 Servlet，
 *   所以列表接口 pathInfo 是 null，单条接口 pathInfo 是 "/1"。
 * - 为什么要 synchronized？Servlet 是单例，store 虽然是 synchronizedMap，
 *   但「先 get 再 put」这种复合操作不是原子的，需要自己加锁。
 * - 第 4 条观察：这里每个方法都在重复「解析 JSON -> 校验 -> 包 Result -> 写响应」，
 *   加上 try/catch 与错误码，一个 CRUD 就写了 200 行。换成 Spring MVC 后，
 *   这些模板代码被 @RestController/@RequestBody/@Valid/@RestControllerAdvice 全部吃掉。
 *
 * 对照前端：
 * - 本类 ≈ Express 里 router.get('/users/:id', ...) 等若干 handler 的合集。
 * - pathInfo 手工解析 ≈ req.params.id，只不过 Express 帮你做了。
 * - writeJson(...) ≈ res.status(200).json({ code: 0, message: 'ok', data })。
 * - 没有全局异常处理时，未捕获异常会变成 Tomcat 的 HTML 500 页面，
 *   前端 res.json() 会直接抛错——这就是为什么真实项目必须有统一异常处理（阶段 8 的 @RestControllerAdvice）。
 */
public class UserServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    // ------------------------------------------------------------------
    // GET：列表 + 单条
    // ------------------------------------------------------------------

    /**
     * GET /api/users        列表（pathInfo 为 null）
     * GET /api/users/       列表（pathInfo 为 "/"）
     * GET /api/users/{id}   单条（pathInfo 为 "/1"）
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();
        Map<Long, User> store = store();

        if (pathInfo == null || pathInfo.isEmpty() || "/".equals(pathInfo)) {
            // 拷贝一份快照再遍历：直接遍历 synchronizedMap 的 values 时若别的线程在改，
            // 会抛 ConcurrentModificationException，复制到 ArrayList 是最省事的做法
            List<User> snapshot;
            synchronized (store) {
                snapshot = new ArrayList<>(store.values());
            }
            writeJson(resp, HttpServletResponse.SC_OK, Result.ok(snapshot));
            return;
        }

        Long id = parseId(pathInfo);
        if (id == null) {
            // 路径参数不合法属于「客户端错误」，用 400 而不是 500：500 意味着服务端有 bug
            writeJson(resp, HttpServletResponse.SC_BAD_REQUEST,
                    Result.fail(400, "路径参数 id 必须是正整数，实际收到: " + pathInfo));
            return;
        }

        User user;
        synchronized (store) {
            user = store.get(id);
        }
        if (user == null) {
            writeJson(resp, HttpServletResponse.SC_NOT_FOUND, Result.fail(404, "用户不存在，id=" + id));
            return;
        }
        writeJson(resp, HttpServletResponse.SC_OK, Result.ok(user));
    }

    // ------------------------------------------------------------------
    // POST：新建
    // ------------------------------------------------------------------

    /**
     * POST /api/users，请求体是 JSON，例如：
     * {"name":"赵六","email":"zhaoliu@example.com","age":26}
     * 成功返回 201 Created + 新对象（含服务端生成的 id 与 createdAt），并在 Location 头给出资源地址。
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User input;
        try {
            input = JsonUtil.fromJson(readBody(req), User.class);
        } catch (IllegalArgumentException e) {
            writeJson(resp, HttpServletResponse.SC_BAD_REQUEST,
                    Result.fail(400, "请求体解析失败：" + e.getMessage()));
            return;
        }

        String error = checkBasics(input);
        if (error != null) {
            writeJson(resp, HttpServletResponse.SC_BAD_REQUEST, Result.fail(400, error));
            return;
        }

        Map<Long, User> store = store();
        long newId = seq().incrementAndGet();

        // 服务端生成 id 与创建时间：客户端传什么都不采信（真实项目还要防「前端伪造 id」的越权写入）
        input.setId(newId);
        input.setCreatedAt(LocalDateTime.now());

        synchronized (store) {
            store.put(newId, input);
        }

        // 201 表示「已创建」，配合 Location 头是 REST 的惯例，前端可以从这里拿到新资源地址
        resp.setHeader("Location", "/api/users/" + newId);
        writeJson(resp, HttpServletResponse.SC_CREATED, Result.ok(input));
    }

    // ------------------------------------------------------------------
    // PUT：整体/局部更新（本示例实现的是「只更新传了的字段」）
    // ------------------------------------------------------------------

    /**
     * PUT /api/users/{id}，请求体只带要改的字段：
     * {"name":"李四（已改名）","age":31}
     * 注意：严格意义上 PUT 应是「整体替换」，局部更新用 PATCH 更准确；
     * 国内团队大量用 PUT 做局部更新，属于约定俗成，面试时要能说清区别。
     */
    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long id = parseId(req.getPathInfo());
        if (id == null) {
            writeJson(resp, HttpServletResponse.SC_BAD_REQUEST,
                    Result.fail(400, "PUT 必须在 URL 上带 id，例如 /api/users/1"));
            return;
        }

        User patch;
        try {
            patch = JsonUtil.fromJson(readBody(req), User.class);
        } catch (IllegalArgumentException e) {
            writeJson(resp, HttpServletResponse.SC_BAD_REQUEST,
                    Result.fail(400, "请求体解析失败：" + e.getMessage()));
            return;
        }

        Map<Long, User> store = store();
        User updated;
        String error;
        synchronized (store) {
            User existing = store.get(id);
            if (existing == null) {
                writeJson(resp, HttpServletResponse.SC_NOT_FOUND, Result.fail(404, "用户不存在，id=" + id));
                return;
            }

            // 先算出「合并后的新对象」再校验，校验通过才写回。
            // 如果直接改 existing 再校验，校验失败时内存里的数据已经被改脏了——这是最常见的半更新 bug。
            updated = new User(
                    existing.getId(),
                    patch.getName() == null ? existing.getName() : patch.getName(),
                    patch.getEmail() == null ? existing.getEmail() : patch.getEmail(),
                    patch.getAge() == null ? existing.getAge() : patch.getAge(),
                    existing.getCreatedAt());

            error = checkBasics(updated);
            if (error == null) {
                store.put(id, updated);
            }
        }

        if (error != null) {
            writeJson(resp, HttpServletResponse.SC_BAD_REQUEST, Result.fail(400, error));
            return;
        }
        writeJson(resp, HttpServletResponse.SC_OK, Result.ok(updated));
    }

    // ------------------------------------------------------------------
    // DELETE：删除
    // ------------------------------------------------------------------

    /**
     * DELETE /api/users/{id}
     * 成功返回 200 + 被删对象的摘要；如果更严格地遵循 REST，也可以返回 204 No Content（无响应体）。
     * 这里返回 200 是为了让前端能看到「到底删了谁」，调试友好。
     */
    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long id = parseId(req.getPathInfo());
        if (id == null) {
            writeJson(resp, HttpServletResponse.SC_BAD_REQUEST,
                    Result.fail(400, "DELETE 必须在 URL 上带 id，例如 /api/users/1"));
            return;
        }

        Map<Long, User> store = store();
        User removed;
        synchronized (store) {
            removed = store.remove(id);
        }
        if (removed == null) {
            writeJson(resp, HttpServletResponse.SC_NOT_FOUND, Result.fail(404, "用户不存在，id=" + id));
            return;
        }

        // 用 LinkedHashMap 而不是 Map.of：Map.of 的 value 为 null 时会抛 NPE，
        // 而 email 等字段完全可能是 null，这种坑在线上很难复现
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deletedId", id);
        data.put("name", removed.getName());
        writeJson(resp, HttpServletResponse.SC_OK, Result.ok(data));
    }

    // ------------------------------------------------------------------
    // 以下都是「因为 Servlet 太原始，所以只能自己写」的辅助方法
    // ------------------------------------------------------------------

    /** 从 ServletContext 取出 Listener 初始化好的「表」 */
    @SuppressWarnings("unchecked")
    private Map<Long, User> store() {
        Object value = getServletContext().getAttribute(AppLifecycleListener.ATTR_USERS);
        if (!(value instanceof Map<?, ?>)) {
            // 说明 Listener 没注册成功。这里直接抛，让问题在第一次请求就暴露，而不是静默返回空列表
            throw new IllegalStateException("ServletContext 中找不到 " + AppLifecycleListener.ATTR_USERS
                    + "，请检查 AppLifecycleListener 是否注册");
        }
        return (Map<Long, User>) value;
    }

    /** 自增主键（模拟数据库的 auto_increment），放在 ServletContext 里保证全局唯一 */
    private AtomicLong seq() {
        Object value = getServletContext().getAttribute(AppLifecycleListener.ATTR_USER_SEQ);
        if (!(value instanceof AtomicLong atomicLong)) {
            throw new IllegalStateException("ServletContext 中找不到 " + AppLifecycleListener.ATTR_USER_SEQ);
        }
        return atomicLong;
    }

    /**
     * 解析路径参数："/1" -> 1L。
     * 返回 null 表示不合法（非数字、0、负数），调用方据此返回 400。
     * Spring MVC 里这一整段被 @PathVariable Long id + 类型转换器取代。
     */
    private Long parseId(String pathInfo) {
        if (pathInfo == null) {
            return null;
        }
        String raw = pathInfo.startsWith("/") ? pathInfo.substring(1) : pathInfo;
        if (raw.endsWith("/")) {
            raw = raw.substring(0, raw.length() - 1);
        }
        if (raw.isEmpty()) {
            return null;
        }
        try {
            long id = Long.parseLong(raw);
            if (id <= 0) {
                return null;
            }
            return id;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 读取请求体字符串。
     * 必须显式 setCharacterEncoding("UTF-8")：不设置时 Tomcat 按 ISO-8859-1 解析请求体，中文直接变乱码，
     * 而且这一步必须在第一次读 body/参数之前做（LogFilter 已统一设置，这里再设一次是防御性写法）。
     * 用 try-with-resources 关掉 reader 是安全的：请求体只能读一次，读完就该释放。
     */
    private String readBody(HttpServletRequest req) throws IOException {
        req.setCharacterEncoding("UTF-8");
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = req.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    /**
     * 最小必要校验。返回 null 表示通过，否则返回错误文案。
     * 这就是 Bean Validation（@NotBlank/@Min/@Max）手写版；practice 的任务 2 会让你把它完善成校验器。
     */
    private String checkBasics(User user) {
        if (user == null) {
            return "请求体不能为空";
        }
        if (user.getName() == null || user.getName().isBlank()) {
            return "name 不能为空";
        }
        if (user.getAge() == null) {
            return "age 不能为空";
        }
        if (user.getAge() < 1 || user.getAge() > 150) {
            return "age 必须在 1~150 之间";
        }
        if (user.getEmail() != null && !user.getEmail().contains("@")) {
            return "email 格式不正确";
        }
        return null;
    }

    /**
     * 统一的 JSON 响应写出：设置状态码 + Content-Type + 序列化。
     * 这三行在每个方法里都出现，practice 的任务 3 会让你把它抽成一个可复用工具方法。
     */
    private void writeJson(HttpServletResponse resp, int status, Result<?> body) throws IOException {
        resp.setStatus(status);
        // charset 写在 Content-Type 里，浏览器才会按 UTF-8 解析中文
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write(JsonUtil.toJson(body));
    }
}
