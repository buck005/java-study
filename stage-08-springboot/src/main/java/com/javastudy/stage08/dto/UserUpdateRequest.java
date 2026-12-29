package com.javastudy.stage08.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 更新用户的入参对象（PUT 全量更新语义）。
 *
 * 【本节目标】
 * 1. 理解 PUT 与 PATCH 的语义差别：PUT 是"整个资源替换"，所以字段全部必填。
 * 2. 理解为什么"修改"场景不能简单复用创建 DTO。
 * 3. 继续熟悉 Jakarta Validation 的注解组合。
 *
 * 【阅读顺序】
 * 字段与注解 -> getter/setter。
 *
 * 【观察点】
 * - PUT /api/users/{id} 的语义是"用请求体整体替换该资源"，因此 name/email/age 都必填；
 *   如果只想改一个字段，应该是 PATCH /api/users/{id} + 部分字段可空 + 动态 SQL。
 *   本项目按 PUT 实现，service 里用一条固定 UPDATE 语句覆盖全部字段。
 * - id 不在请求体里，而是放在 URL 路径上（资源定位用路径，这是 REST 的核心思想）。
 *   如果把 id 同时放 body 和 path，就会出现"两个 id 不一致该信谁"的坑。
 * - status 与创建时不同：修改时它是必填的（因为 PUT 是全量替换，不传就意味着"清空"）。
 *   如果业务希望"不传就保持不变"，那语义上更像 PATCH，服务端要区分 null 的两种含义，
 *   通常的解法是用 Optional 包一层或者用独立的 patch DTO。
 * - 校验分组的做法在这里同样适用：可以定义 Update 分组，让 @Size 只在更新时生效。
 */
public class UserUpdateRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 2, max = 20, message = "用户名长度必须在 2~20 之间")
    private String name;

    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过 100")
    private String email;

    @NotNull(message = "年龄不能为空")
    @Min(value = 1, message = "年龄不能小于 1")
    @Max(value = 150, message = "年龄不能大于 150")
    private Integer age;

    /** 状态必填：0 = 禁用，1 = 正常 */
    @NotNull(message = "状态不能为空")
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
