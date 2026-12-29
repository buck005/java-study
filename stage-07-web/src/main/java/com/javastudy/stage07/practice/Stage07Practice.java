package com.javastudy.stage07.practice;

import com.javastudy.stage07.model.User;
import com.javastudy.stage07.util.JsonUtil;
import com.javastudy.stage07.util.Result;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 阶段 7 练习：三个任务 + 参考答案。
 *
 * 【本节目标】
 * 1. 任务 1：给 GET /api/users 加分页参数 page / size（前端列表页 100% 会遇到）。
 * 2. 任务 2：给 POST /api/users 加参数校验（等价于后端的 Bean Validation）。
 * 3. 任务 3：把「写 JSON 响应」的三行模板代码抽成工具方法（等价于统一响应拦截器）。
 *
 * 【阅读顺序】
 * 先只看任务 1/2/3 的 TODO 方法与上方注释，自己动手写；
 * 写完运行 `java -cp ... com.javastudy.stage07.practice.Stage07Practice` 看 runSelfCheck 的输出；
 * 卡住了再翻到文件底部的「参考答案」区域对照。
 *
 * 【观察点】
 * - 三个 TODO 方法都直接抛 UnsupportedOperationException，这样你忘了实现会立刻报错，
 *   不会静默返回错误结果（比返回 null 好排查得多）。
 * - 参考答案的方法名都带 Reference 后缀，runSelfCheck 只调用它们，
 *   所以你即使没做 TODO，这个类也能跑出结果，方便先看效果。
 * - 这里不启动 Tomcat：分页、校验、响应用的都是纯内存对象，可以脱离容器单独验证。
 *   这也是单元测试的思路——把业务逻辑从 Servlet 里抽出来，才测得动（阶段 9 会正式写 JUnit）。
 *
 * 对照前端：
 * - 分页接口返回 { list, page, size, total, totalPages }，与 Element Plus / Ant Design 的 Table 分页字段基本一致。
 * - 校验 ≈ 前端的 yup/zod 规则，但后端必须再校验一遍：前端校验只是体验，后端校验才是安全边界。
 * - 统一响应工具方法 ≈ axios 响应拦截器里统一 res.json() 的那层处理。
 */
public class Stage07Practice {

    /** 直接运行本类即可看到参考答案的效果，不需要启动 Tomcat */
    public static void main(String[] args) {
        runSelfCheck();
    }

    // ==================================================================
    // 任务 1：分页
    // ==================================================================
    /**
     * TODO 任务 1：实现分页。
     *
     * 要求：
     * 1. page 从 1 开始；page < 1 时按 1 处理（容错，不要把 0 当第一页）。
     * 2. size <= 0 时用默认值 10；size > 100 时截断为 100（防止前端传 size=100000 把内存打爆）。
     * 3. 总数 total 是「过滤后的总条数」，totalPages = ceil(total / size)，total 为 0 时 totalPages 为 0。
     * 4. 页码越界（from >= total）返回空列表，不要抛异常——用户翻到最后一页再点下一页很常见。
     * 5. 返回 PageResult，字段为 list / page / size / total / totalPages。
     *
     * 坑：
     * - 用 subList 时必须先判断下标范围，否则 IndexOutOfBoundsException 变成 500。
     * - totalPages 用 (total + size - 1) / size 做向上取整，别用 double 再强转，容易出现 3.0000000001 这类问题。
     * - 真实项目分页在数据库里做（LIMIT offset, size），不是在内存里 subList；
     *   内存分页只适合数据量小的配置表或教学示例。
     */
    public static PageResult<User> page(List<User> all, int page, int size) {
        throw new UnsupportedOperationException("TODO 任务 1：请实现分页逻辑，参考文件底部的 pageReference");
    }

    // ==================================================================
    // 任务 2：参数校验
    // ==================================================================
    /**
     * TODO 任务 2：实现创建用户的参数校验。
     *
     * 要求（返回所有错误信息，而不是遇到第一个就返回，这样前端能一次性把表单错误标红）：
     * 1. name：不能为 null、不能是空白字符串（"   " 也算空）、长度不超过 20。
     * 2. age：不能为 null，且必须在 1~150 之间。
     * 3. email：不能为 null/空白，且必须包含 "@"（教学示例，真实项目用正则或 @Email）。
     * 4. 全部通过时返回空列表（不是 null，调用方可以放心 for 循环）。
     *
     * 坑：
     * - 用 name.isBlank() 而不是 name.isEmpty()，"  " 用 isEmpty 判断会通过。
     * - age 用 Integer 而不是 int，才能区分「没传」和「传了 0」。
     * - 这里只做格式校验；「邮箱是否已被注册」属于业务校验，要查库，必须放在 Service 层。
     *
     * 对照 Spring：@NotBlank(message="name 不能为空") + @Min(1) + @Max(150)
     * 由 @Valid + MethodArgumentNotValidException 全局处理，阶段 8 会写。
     */
    public static List<String> validate(User user) {
        throw new UnsupportedOperationException("TODO 任务 2：请实现参数校验，参考文件底部的 validateReference");
    }

    // ==================================================================
    // 任务 3：统一响应写出
    // ==================================================================
    /**
     * TODO 任务 3：把「设置状态码 + 设置 Content-Type + 序列化写出」抽成一个可复用的工具方法。
     *
     * 要求：
     * 1. 参数：HttpServletResponse、HTTP 状态码、Result 响应体。
     * 2. 必须设置 Content-Type 为 application/json;charset=UTF-8，否则中文乱码。
     * 3. 用 JsonUtil.toJson 序列化后写入 response.getWriter()。
     * 4. 方法签名 throws IOException（写响应可能因客户端断开而失败，交给容器处理）。
     *
     * 坑：
     * - setStatus 要在 getWriter().write 之前调用；响应一旦提交（flush），再改状态码无效。
     * - 不要把 Result 泛型写成 Result<Object>，用 Result<?> 才能接收任意 Result<T>。
     * - 抽取之后 UserServlet 里 5 个方法各少 3 行，这就是「消除重复」的最小收益；
     *   更大的收益在阶段 8——Spring 用 @RestController 一行注解把整个序列化过程自动化了。
     */
    public static void writeJson(HttpServletResponse resp, int status, Result<?> body) throws IOException {
        throw new UnsupportedOperationException("TODO 任务 3：请抽取统一响应写出方法，参考文件底部的 writeJsonReference");
    }

    // ==================================================================
    // 分页结果载体
    // ==================================================================
    /**
     * 分页结果。字段名与前端表格组件（Element Plus 的 el-pagination、Ant Design 的 Table）对齐。
     * 用不可变对象（final 字段 + 构造赋值）：分页结果是「某一刻的快照」，中途被改会很难排查。
     */
    public static class PageResult<T> {

        private final List<T> list;
        private final int page;
        private final int size;
        private final int total;
        private final int totalPages;

        public PageResult(List<T> list, int page, int size, int total, int totalPages) {
            this.list = list;
            this.page = page;
            this.size = size;
            this.total = total;
            this.totalPages = totalPages;
        }

        // Jackson 序列化依赖 getter，字段名就是 JSON 的 key
        public List<T> getList() {
            return list;
        }

        public int getPage() {
            return page;
        }

        public int getSize() {
            return size;
        }

        public int getTotal() {
            return total;
        }

        public int getTotalPages() {
            return totalPages;
        }
    }

    // ##################################################################
    // ============================ 参考答案 ============================
    // 先自己做，做完再往下看。下面是任务 1/2/3 的参考实现。
    // ##################################################################

    /**
     * 任务 1 参考答案：内存分页。
     * 关注点：参数容错 -> 算总数 -> 算下标 -> 安全截取。
     */
    public static PageResult<User> pageReference(List<User> all, int page, int size) {
        List<User> source = all == null ? List.of() : all;

        // 1) 参数容错：这些 if 是接口健壮性的一半，别指望前端一定传对
        int safeSize = size <= 0 ? 10 : Math.min(size, 100);
        int safePage = Math.max(page, 1);

        // 2) 总数与总页数（向上取整）
        int total = source.size();
        int totalPages = total == 0 ? 0 : (total + safeSize - 1) / safeSize;

        // 3) 计算本次要取的区间 [from, to)
        int from = (safePage - 1) * safeSize;
        List<User> pageList;
        if (from >= total) {
            // 4) 越界不报错，返回空列表
            pageList = List.of();
        } else {
            int to = Math.min(from + safeSize, total);
            // 复制一份，避免把原 List 的视图暴露出去（视图会随原 List 修改而变化，很坑）
            pageList = new ArrayList<>(source.subList(from, to));
        }
        return new PageResult<>(pageList, safePage, safeSize, total, totalPages);
    }

    /**
     * 任务 2 参考答案：收集所有错误。
     * 注意「不要提前 return」：前端一次性拿到全部错误，表单才能一次标红所有字段。
     */
    public static List<String> validateReference(User user) {
        List<String> errors = new ArrayList<>();
        if (user == null) {
            errors.add("请求体不能为空");
            return errors;
        }
        if (user.getName() == null || user.getName().isBlank()) {
            errors.add("name 不能为空");
        } else if (user.getName().length() > 20) {
            errors.add("name 长度不能超过 20 个字符");
        }
        if (user.getAge() == null) {
            errors.add("age 不能为空");
        } else if (user.getAge() < 1 || user.getAge() > 150) {
            errors.add("age 必须在 1~150 之间");
        }
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            errors.add("email 不能为空");
        } else if (!user.getEmail().contains("@")) {
            errors.add("email 格式不正确");
        }
        return errors;
    }

    /**
     * 任务 3 参考答案：统一写出 JSON。
     * 这个方法就是 UserServlet.writeJson 的公开版本，可以给所有 Servlet 复用。
     */
    public static void writeJsonReference(HttpServletResponse resp, int status, Result<?> body) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write(JsonUtil.toJson(body));
    }

    // ==================================================================
    // 自检：不启动服务，直接跑参考答案，观察输出
    // ==================================================================
    /**
     * 运行入口：
     *   java -cp <classpath> com.javastudy.stage07.Main practice
     * 或
     *   java -cp <classpath> com.javastudy.stage07.practice.Stage07Practice
     *
     * 输出说明：每一段先打印「输入」，再打印 JSON 结果，
     * 你可以对照 pageReference / validateReference 的注释验证边界行为是否如预期。
     */
    public static void runSelfCheck() {
        List<User> users = demoUsers();

        System.out.println("========== 任务 1：分页 ==========");
        System.out.println("总数据量：" + users.size());

        PageResult<User> firstPage = pageReference(users, 1, 2);
        System.out.println("page=1,size=2 -> " + JsonUtil.toJson(firstPage));

        PageResult<User> secondPage = pageReference(users, 2, 2);
        System.out.println("page=2,size=2 -> " + JsonUtil.toJson(secondPage));

        // 边界：page 传 0 应当被纠正为 1；size 传负数应当回落到默认 10
        PageResult<User> fixedPage = pageReference(users, 0, -1);
        System.out.println("page=0,size=-1（容错后 page=1,size=10）-> " + JsonUtil.toJson(fixedPage));

        // 边界：页码越界应返回空列表而不是报错
        PageResult<User> overflowPage = pageReference(users, 99, 2);
        System.out.println("page=99,size=2（越界）-> " + JsonUtil.toJson(overflowPage));

        System.out.println();
        System.out.println("========== 任务 2：参数校验 ==========");

        User blankName = new User(null, "   ", "a@example.com", 20, null);
        System.out.println("name 全是空格 -> " + validateReference(blankName));

        User badAge = new User(null, "赵六", "zhaoliu@example.com", 200, null);
        System.out.println("age=200 -> " + validateReference(badAge));

        User everythingWrong = new User(null, "", "not-an-email", null, null);
        System.out.println("多个字段都错 -> " + validateReference(everythingWrong));

        User valid = new User(null, "赵六", "zhaoliu@example.com", 26, null);
        System.out.println("合法数据 -> " + validateReference(valid) + "（空列表表示通过）");

        System.out.println();
        System.out.println("========== 任务 3：统一响应 ==========");
        // writeJsonReference 需要真实的 HttpServletResponse，这里不启动服务，只展示它会写出的内容。
        // 想看真实效果：启动 Main，然后 curl -i http://localhost:8080/api/users/1
        System.out.println("成功响应体：" + JsonUtil.toJson(Result.ok(firstPage)));
        System.out.println("失败响应体：" + JsonUtil.toJson(Result.fail(400, String.join("；", validateReference(badAge)))));
        System.out.println();
        System.out.println("提示：做完自己的 TODO 实现后，把 runSelfCheck 里的 *Reference 调用换成你自己的方法再跑一遍。");
    }

    /** 造 5 条演示数据，直接用 User 的全参构造 */
    private static List<User> demoUsers() {
        LocalDateTime now = LocalDateTime.now();
        List<User> users = new ArrayList<>();
        users.add(new User(1L, "张三", "zhangsan@example.com", 28, now.minusDays(5)));
        users.add(new User(2L, "李四", "lisi@example.com", 30, now.minusDays(4)));
        users.add(new User(3L, "王五", "wangwu@example.com", 24, now.minusDays(3)));
        users.add(new User(4L, "赵六", "zhaoliu@example.com", 26, now.minusDays(2)));
        users.add(new User(5L, "孙七", "sunqi@example.com", 35, now.minusDays(1)));
        return users;
    }
}
