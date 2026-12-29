package com.javastudy.stage08.service;

import com.javastudy.stage08.dto.PageResult;
import com.javastudy.stage08.dto.UserCreateRequest;
import com.javastudy.stage08.dto.UserQuery;
import com.javastudy.stage08.dto.UserUpdateRequest;
import com.javastudy.stage08.entity.User;

/**
 * 用户业务接口：定义"能做什么"，不关心"怎么存"。
 *
 * 【本节目标】
 * 1. 理解为什么要先写接口再写实现（面向接口编程）。
 * 2. 认识分层边界：controller 只依赖这个接口，不认识 UserMapper。
 *
 * 【阅读顺序】
 * 方法签名 -> 实现类 UserServiceImpl。
 *
 * 【观察点】
 * - ★ 接口的价值不是"以后可能有多个实现"，而是解耦与可测试：
 *   controller 的单元测试可以塞一个假实现（mock），完全不碰数据库。
 *   同时 Spring AOP 的 JDK 动态代理正是基于接口的（有接口默认 JDK 代理，没接口才用 CGLIB）。
 *   前端对照：相当于先定义 `interface UserApi`，再写 `class UserApiImpl implements UserApi`。
 * - 方法签名只用 DTO 和实体，不出现 HttpServletRequest / Result —— 业务层不该知道 HTTP 的存在，
 *   否则将来换成定时任务、消息队列消费时就没法复用了。
 * - 返回值直接是业务对象，异常直接抛 BizException：错误用异常表达，成功用返回值表达，
 *   不要发明 "Result<Boolean> 里再套 success 字段" 这种双重包装。
 * - 本接口的注释只写"契约"（做什么、抛什么异常），实现细节留给 impl，避免两处维护同一段话。
 */
public interface UserService {

    /**
     * 分页查询用户。
     *
     * @param query 分页与筛选条件，内部会做边界修正
     * @return 分页结果，list 永不为 null
     */
    PageResult<User> page(UserQuery query);

    /**
     * 按 id 查询单个用户。
     *
     * @throws com.javastudy.stage08.common.BizException 用户不存在时抛 NOT_FOUND
     */
    User findById(Long id);

    /**
     * 创建用户。
     *
     * @throws com.javastudy.stage08.common.BizException 用户名已存在时抛 PARAM_ERROR
     */
    User create(UserCreateRequest request);

    /**
     * 全量更新用户。
     *
     * @throws com.javastudy.stage08.common.BizException 用户不存在抛 NOT_FOUND、用户名冲突抛 PARAM_ERROR
     */
    User update(Long id, UserUpdateRequest request);

    /**
     * 删除用户。
     *
     * @throws com.javastudy.stage08.common.BizException 用户不存在时抛 NOT_FOUND
     */
    void delete(Long id);
}
