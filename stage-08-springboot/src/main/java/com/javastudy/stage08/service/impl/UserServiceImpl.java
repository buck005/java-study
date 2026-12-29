package com.javastudy.stage08.service.impl;

import com.javastudy.stage08.common.BizException;
import com.javastudy.stage08.common.ErrorCode;
import com.javastudy.stage08.dto.PageResult;
import com.javastudy.stage08.dto.UserCreateRequest;
import com.javastudy.stage08.dto.UserQuery;
import com.javastudy.stage08.dto.UserUpdateRequest;
import com.javastudy.stage08.entity.User;
import com.javastudy.stage08.event.UserCreatedEvent;
import com.javastudy.stage08.mapper.UserMapper;
import com.javastudy.stage08.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 用户业务实现：事务、业务校验、事件发布都在这一层。
 *
 * 【本节目标】
 * 1. 掌握 @Service 的语义，以及构造器注入（Spring 官方推荐的注入方式）。
 * 2. 掌握 @Transactional 的常用属性：rollbackFor、readOnly，并理解它为什么可能失效。
 * 3. 理解"业务校验在前、写库在后"的顺序，以及事件发布的位置。
 *
 * 【阅读顺序】
 * 构造方法（注入）-> page -> findById -> create -> update -> delete -> 类尾的失效场景清单。
 *
 * 【观察点】
 * - ★ 构造器注入 vs @Autowired 字段注入：
 *   字段注入靠反射强行赋值，缺点有三：字段可以是 final 吗？不能；脱离 Spring 能 new 出来测试吗？不能；
 *   依赖太多时看不出来（方法签名里没痕迹）。构造器注入三点都解决，而且依赖一多构造函数变长，
 *   会"逼"你意识到这个类职责太重了。Spring 4.3 起，只有一个构造器时连 @Autowired 都不用写。
 * - ★ @Transactional 本质是 AOP：Spring 给本 Bean 套一层代理，方法执行前开启事务、正常返回后提交、
 *   抛异常时回滚。所以它只在"通过代理调用"时生效 —— 见类尾注释里的失效场景。
 * - rollbackFor = Exception.class：Spring 默认只对 RuntimeException/Error 回滚，
 *   加上它以后，受检异常也会回滚。本工程的业务异常本来就是 RuntimeException（默认就会回滚），
 *   写出来是为了让语义显式可见，也是团队规范里最容易被漏掉的一行。
 * - readOnly = true：声明式地告诉驱动"这条事务不写库"。好处是
 *   (1) 部分数据库/连接池可以把连接切到只读模式，减少锁竞争；
 *   (2) Hibernate 之类会跳过脏检查。对 MyBatis 影响不大，但坚持写能让代码意图清晰、也能防止误写。
 * - ★ 事务里不要做慢操作：发邮件、调第三方 HTTP、sleep 都会拖长事务持有连接的时间，
 *   高并发下连接池很快被占满。本工程把"发欢迎邮件"通过事件 + @Async 挪到事务外，正是这个原因。
 */
@Service
/*
 * ↑ @Service = @Component 的语义化别名。
 * 功能上和 @Component 完全一样（都会被组件扫描注册成 Bean），区别只在"读代码时一眼看出这是业务层"。
 * 同族还有 @Controller（Web 层）、@Repository（持久层，额外带异常转换）。
 * 前端对照：相当于 DI 容器里的 `container.register('userService', UserServiceImpl)`。
 */
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

    /** 持久层依赖：由 Spring 注入代理对象（不是我们自己 new 的） */
    private final UserMapper userMapper;

    /**
     * 事件发布器：Spring 容器的"广播站"。
     * ApplicationEventPublisher 由容器自带，任何 Bean 都可以注入它。
     */
    private final ApplicationEventPublisher eventPublisher;

    /** 构造器注入：Spring 4.3+ 单构造器时可省略 @Autowired */
    public UserServiceImpl(UserMapper userMapper, ApplicationEventPublisher eventPublisher) {
        this.userMapper = userMapper;
        this.eventPublisher = eventPublisher;
    }

    /**
     * 分页查询：只读事务。
     * <p>
     * 注意"先 count 再 select"两次查询之间可能有别人插入数据，导致 total 与 list 轻微不一致。
     * 对列表页来说这点误差可以接受；金融类场景需要一致性读（可重复读隔离级别或快照）。
     */
    @Override
    @Transactional(readOnly = true)
    public PageResult<User> page(UserQuery query) {
        // 边界修正必须在换算 offset 之前做，否则 size=99999 会直接打进 SQL
        query.normalize();

        long total = userMapper.countByKeyword(query.getKeyword());
        // 总数为 0 时直接返回空列表，省一次 SQL
        List<User> list = total == 0
                ? List.of()
                : userMapper.selectPage(query.getKeyword(), query.offset(), query.getSize());

        log.debug("[查询] 分页 page={}, size={}, keyword={}, total={}",
                query.getPage(), query.getSize(), query.getKeyword(), total);
        return PageResult.of(total, query.getPage(), query.getSize(), list);
    }

    /**
     * 按 id 查询：查不到就抛业务异常，让全局处理器统一翻成 404。
     * <p>
     * 另一种风格是返回 Optional 让调用方决定，但 controller 里会多一层 ifPresent/orElseThrow，
     * 对 Web 接口来说"查不到 = 404"是确定的语义，直接在 service 里抛更省事。
     */
    @Override
    @Transactional(readOnly = true)
    public User findById(Long id) {
        User user = userMapper.findById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在: id=" + id);
        }
        return user;
    }

    /**
     * 创建用户：唯一性校验 -> 写库 -> 发布事件 -> 回查完整记录。
     * <p>
     * 为什么要在 service 里再查一次重名，而不是只靠数据库唯一索引？
     * 唯一索引是最后一道防线（并发下唯一可靠的防线），但它报出的异常是
     * DuplicateKeyException，前端只能看到"服务器内部错误"。
     * 所以：应用层先查一次给出友好提示，数据库索引兜住并发窗口，两者配合才完整。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public User create(UserCreateRequest request) {
        // 1) 业务校验：用户名不能重复（excludeId 传 null 表示没有"自己"要排除）
        if (userMapper.countByName(request.getName(), null) > 0) {
            throw new BizException(ErrorCode.PARAM_ERROR, "用户名已存在: " + request.getName());
        }

        // 2) DTO -> Entity。手动赋值虽然啰嗦，但字段少时可读性最好；
        //    字段多了可以上 MapStruct / BeanUtils.copyProperties（注意后者是浅拷贝且会连 id 一起拷）
        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setAge(request.getAge());
        user.setStatus(request.getStatus() == null ? 1 : request.getStatus());

        // 3) 落库。@Options(useGeneratedKeys) 已经把自增 id 回填到 user.getId()
        userMapper.insert(user);
        log.info("[创建] 用户已创建 id={}, name={}", user.getId(), user.getName());

        // 4) 发布事件：同步地通知所有监听者（本工程里监听者再去异步发邮件）。
        //    好处是 service 不需要知道"创建用户之后还有谁会关心"，加新逻辑时不用改这里。
        //    注意这不是消息队列：进程挂了事件就没了，也不支持跨服务。真实项目用 MQ/RocketMQ。
        eventPublisher.publishEvent(new UserCreatedEvent(user.getId(), user.getName(), user.getEmail()));

        // 5) 回查：createdAt 是数据库默认值填的，Java 对象上还是 null，所以重新查一次拿完整数据。
        //    同事务内查询能看到自己刚插入的数据（写后读一致性）。
        return userMapper.findById(user.getId());
    }

    /**
     * 更新用户：先判存在 -> 判重名（排除自己）-> 全量更新 -> 回查。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public User update(Long id, UserUpdateRequest request) {
        User existing = userMapper.findById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在: id=" + id);
        }

        // 用户名可能被改成别人已占用的值；排除自己，否则"只改邮箱不改名字"也会被误判成重名
        if (userMapper.countByName(request.getName(), id) > 0) {
            throw new BizException(ErrorCode.PARAM_ERROR, "用户名已存在: " + request.getName());
        }

        User user = new User();
        user.setId(id);
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setAge(request.getAge());
        user.setStatus(request.getStatus());

        int rows = userMapper.update(user);
        if (rows == 0) {
            // 极端并发：查询之后、更新之前被别人删掉了
            throw new BizException(ErrorCode.NOT_FOUND, "用户已被删除，更新失败: id=" + id);
        }
        log.info("[更新] 用户已更新 id={}, name={}", id, user.getName());

        return userMapper.findById(id);
    }

    /**
     * 删除用户：影响行数为 0 说明本来就不存在，按 404 处理。
     * <p>
     * 注意 update 语句的影响行数不能当"是否成功"的绝对依据：MySQL 默认把"值没变化"算作 0 行，
     * 所以这里对 update 先查存在性再执行，而不是只看行数（delete 则可以用行数判断）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        int rows = userMapper.deleteById(id);
        if (rows == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在: id=" + id);
        }
        log.info("[删除] 用户已删除 id={}", id);
    }

    /*
     * ==================================================================================
     * 【扩展阅读】@Transactional 失效的 5 个经典场景（面试高频，生产高频）
     *
     * 1. 同类内部自调用。假设本类中 page() 里写了 this.create()，this 是"原始对象"而不是代理对象，
     *    create() 上的 @Transactional 完全不会生效。
     *    原因：事务增强逻辑写在代理里，自调用绕过了代理。
     *    解法：把方法拆到另一个 Bean；或注入自己（@Lazy self）；或用 AopContext.currentProxy()
     *         （需要 @EnableAspectJAutoProxy(exposeProxy = true)）。
     *
     * 2. 方法不是 public。Spring 的 CGLIB/JDK 代理默认只拦 public 方法，private/protected 上的注解无声失效。
     *
     * 3. 异常被自己 try-catch 掉了。捕获后不再抛出，代理看不到异常，自然照常提交事务。
     *    解法：catch 里继续 throw，或手动 TransactionAspectSupport.currentTransactionStatus().setRollbackOnly()。
     *
     * 4. 抛出的异常类型不匹配 rollbackFor。默认只回滚 RuntimeException/Error，
     *    抛受检异常（IOException 等）会"提交一半"。所以规范里统一写 rollbackFor = Exception.class。
     *
     * 5. 类没有被 Spring 管理，或数据库引擎不支持事务。@Service 忘了加、对象是自己 new 的，
     *    都没有代理；MySQL 的 MyISAM 引擎根本不支持事务（InnoDB 才支持）。
     *
     * 补充：@Transactional 的传播行为（propagation）默认是 REQUIRED —— 有事务就加入，没有就新建。
     * 需要"无论外部有没有事务，都独立提交"（比如记录操作日志）时用 REQUIRES_NEW。
     * ==================================================================================
     */
}
