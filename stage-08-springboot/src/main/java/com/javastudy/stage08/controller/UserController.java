package com.javastudy.stage08.controller;

import com.javastudy.stage08.annotation.LogExecution;
import com.javastudy.stage08.common.Result;
import com.javastudy.stage08.dto.PageResult;
import com.javastudy.stage08.dto.UserCreateRequest;
import com.javastudy.stage08.dto.UserQuery;
import com.javastudy.stage08.dto.UserUpdateRequest;
import com.javastudy.stage08.entity.User;
import com.javastudy.stage08.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户 REST 接口：整个 HTTP 层的门面，只做「收参数 -> 交给 service -> 包 Result」。
 *
 * 【本节目标】
 * 1. 掌握 Spring MVC 的 6 个映射注解：@RestController / @RequestMapping / @GetMapping /
 *    @PostMapping / @PutMapping / @DeleteMapping。
 * 2. 理解 @PathVariable、@RequestBody、@RequestParam 分别从 HTTP 报文的哪个位置取值。
 * 3. 理解 @Valid 的触发时机，以及为什么校验失败会变成 400 而不是继续执行方法体。
 *
 * 【阅读顺序】
 * 类注解 -> page（列表）-> findById（详情）-> create（新增）-> update（修改）-> delete（删除）。
 *
 * 【观察点】
 * - ★ @RestController = @Controller + @ResponseBody：
 *   @Controller 只是把类注册成"处理器"，方法返回值默认被当成"视图名"（去找 templates/xxx.html）；
 *   加了 @ResponseBody 才改成"把返回值用 Jackson 序列化成 JSON 写进响应体"。
 *   前端对照：@RequestMapping("/api/users") 相当于 express.Router() 挂载前缀，
 *   @GetMapping("/{id}") 相当于 router.get('/:id', handler)。
 * - ★ 参数来源速查（这是 Spring MVC 最该背下来的一张表）：
 *     @PathVariable  -> URL 路径里的 {id}
 *     @RequestParam  -> query string 或 form 表单（?page=1&size=10）
 *     @RequestBody   -> 请求体，由 Jackson 反序列化（只能是 application/json 这类结构化格式）
 *     @RequestHeader -> 请求头
 *     不加注解的普通对象 -> 按字段名从 query/form 逐个绑定（本项目 UserQuery 的注释里有对照）
 * - ★ @Valid 的作用：要求 Spring 在调用方法前，用 Hibernate Validator 校验这个对象，
 *   不通过就抛 MethodArgumentNotValidException，方法体根本不执行，由 GlobalExceptionHandler 转成 400。
 *   注意：@Valid 加在 @RequestBody 参数上校验请求体对象；校验 query 参数上的单字段约束
 *   需要类上有 @Validated（见下面类注解的说明）。
 * - ★ 类上的 @Validated：让 Spring 为 Controller 生成一个校验代理，从而让 @PathVariable @Min(1)
 *   这类"方法参数级约束"生效；失败时抛 ConstraintViolationException。
 *   只写在参数上、类上不写 @Validated 的话，这些约束会被静默忽略（另一个高频坑）。
 * - 所有方法都返回 Result<T>：成功路径统一结构，错误路径交给全局异常处理器，Controller 里一行 try-catch 都没有。
 */
@RestController
@RequestMapping("/api/users")
@Validated
public class UserController {

    /**
     * 构造器注入：注入的是 UserService 的代理对象（可能同时带着事务、AOP 的增强）。
     * 注意这里从来没有 new UserServiceImpl()，对象由 IoC 容器创建、装配、管理生命周期。
     */
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * 分页查询：GET /api/users?page=1&size=3&keyword=张
     * <p>
     * defaultValue 让 page/size 可以不传；required = false 让 keyword 可以为 null。
     * 这里也可以直接写 page(UserQuery query) 让 Spring 按字段名自动绑定（少写一堆 @RequestParam），
     * 显式写出来的好处是：路径、参数名、默认值一眼可见，前端对着方法签名就能联调。
     */
    @GetMapping
    @LogExecution("用户列表")
    public Result<PageResult<User>> page(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "keyword", required = false) String keyword) {

        UserQuery query = new UserQuery();
        query.setPage(page);
        query.setSize(size);
        query.setKeyword(keyword);
        // 边界修正（page<1、size>100 等）统一在 service 内做，Controller 不重复判断
        return Result.ok(userService.page(query));
    }

    /**
     * 详情：GET /api/users/1
     * <p>
     * {id} 是路径变量，@PathVariable 把它取出来并自动转成 Long。
     * @Min(1) 由类上的 @Validated 驱动生效：/api/users/0 会直接 400，不会进业务代码。
     * 用户不存在时 service 抛 BizException(NOT_FOUND)，最终响应 404 + code=40401。
     */
    @GetMapping("/{id}")
    public Result<User> findById(@PathVariable("id") @Min(value = 1, message = "id 必须大于 0") Long id) {
        return Result.ok(userService.findById(id));
    }

    /**
     * 新增：POST /api/users，请求体 {"name":"张三","email":"a@b.com","age":28}
     * <p>
     * 链路：JSON -> HttpMessageConverter(Jackson) -> UserCreateRequest -> @Valid 校验
     *      -> service.create（事务 + 重名校验 + 发事件）-> Result.ok(新用户)。
     * 真实项目通常返回 201 Created + Location 头；本项目统一返回 200 + 业务 code，简化前端处理。
     */
    @PostMapping
    @LogExecution("创建用户")
    public Result<User> create(@RequestBody @Valid UserCreateRequest request) {
        return Result.ok(userService.create(request));
    }

    /**
     * 修改：PUT /api/users/1（全量更新，字段全部必填）
     * <p>
     * PUT 是幂等的：同样的请求体发 10 次，结果与发 1 次相同。这也是可以放心重试的前提。
     */
    @PutMapping("/{id}")
    public Result<User> update(@PathVariable("id") @Min(value = 1, message = "id 必须大于 0") Long id,
                               @RequestBody @Valid UserUpdateRequest request) {
        return Result.ok(userService.update(id, request));
    }

    /**
     * 删除：DELETE /api/users/1
     * <p>
     * Result.ok() 的 data 为 null：删除没有"返回对象"可给，用 200 + code=0 表示成功即可。
     * 幂等性讨论：删已删除的 id 这里返回 404，严格说也是幂等（状态不变），只是把"没删到"当成错误告知调用方。
     */
    @DeleteMapping("/{id}")
    @LogExecution("删除用户")
    public Result<Void> delete(@PathVariable("id") @Min(value = 1, message = "id 必须大于 0") Long id) {
        userService.delete(id);
        return Result.ok();
    }
}
