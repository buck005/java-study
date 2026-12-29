package com.javastudy.stage08.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 创建用户的入参对象（DTO = Data Transfer Object）。
 *
 * 【本节目标】
 * 1. 掌握 Jakarta Validation 的常用注解，并理解"声明式校验"与"手写 if"的区别。
 * 2. 理解为什么入参要用独立的 DTO，而不是直接拿实体 User 接请求体。
 * 3. 认识"校验分组"概念：同一个 DTO 在新增和修改时需要不同的校验规则。
 *
 * 【阅读顺序】
 * 字段上的注解 -> getter/setter（Jackson 反序列化靠 setter）。
 *
 * 【观察点】
 * - ★ 为什么不用 User 直接接请求体？
 *   User 里有 id、createdAt，如果直接接收，恶意请求可以传 id 覆盖别人的数据、
 *   传 createdAt 伪造时间；更别说 status 这种字段可能只允许管理员改。
 *   DTO 只暴露"允许客户端设置"的字段，这是一种安全边界（前端对照：请求体 TS 类型 ≠ 数据库模型）。
 * - 每个注解 = 一个 ConstraintValidator 实现，等价于手写：
 *     if (name == null || name.isBlank()) throw new BizException(PARAM_ERROR, "用户名不能为空");
 *   区别是它由框架在进入 Controller 方法之前统一执行，错误信息会被 MethodArgumentNotValidException 收集。
 * - @NotBlank vs @NotNull vs @NotEmpty：
 *     @NotNull  只判 null（"" 和 " " 都通过，对字符串基本没用）
 *     @NotEmpty 判 null + 长度 > 0（" " 通过）
 *     @NotBlank 判 null + 去掉首尾空白后长度 > 0（字符串场景的正确选择）
 * - @Min/@Max 只对数字生效；作用在包装类型 Integer 上时，null 会直接通过（需要 @NotNull 兜底）。
 * - ★ 校验分组（groups）概念：注解都有 groups 属性，默认是 Default 组。
 *   @Valid 只触发 Default 组。想让"新增必须填密码、修改不必填"，可以定义
 *   interface Create {} / interface Update {} 两个空标记接口，然后写
 *   @NotBlank(groups = Create.class)，Controller 端用 @Validated(Create.class) 指定组。
 *   本工程新增/修改分成两个 DTO，是更简单的替代方案，效果等价且可读性更好。
 * - ★ 校验注解只是"第一道闸门"，不能替代业务校验：
 *   格式对不对用注解，用户名是否已被占用只能查库（见 UserServiceImpl）。
 */
public class UserCreateRequest {

    /** 用户名：不能为空，长度 2~20 */
    @NotBlank(message = "用户名不能为空")
    @Size(min = 2, max = 20, message = "用户名长度必须在 2~20 之间")
    private String name;

    /** 邮箱：格式必须合法。@Email 默认也允许 null，所以配 @NotBlank 一起用 */
    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过 100")
    private String email;

    /** 年龄：必填，1~150 */
    @NotNull(message = "年龄不能为空")
    @Min(value = 1, message = "年龄不能小于 1")
    @Max(value = 150, message = "年龄不能大于 150")
    private Integer age;

    /** 状态：可不传，默认 1（正常）。传了才校验范围 */
    @Min(value = 0, message = "状态只能是 0 或 1")
    @Max(value = 1, message = "状态只能是 0 或 1")
    private Integer status;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Integer getAge() {
        return age;
    }

    public void setAge(Integer age) {
        this.age = age;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
