package com.javastudy.stage08.listener;

import com.javastudy.stage08.async.AsyncTaskService;
import com.javastudy.stage08.event.UserCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 用户创建事件的监听器：模拟"注册成功后发欢迎邮件"。
 *
 * 【本节目标】
 * 1. 掌握 @EventListener 的用法：方法参数类型就是"订阅的事件类型"。
 * 2. 理解监听器与发布者的解耦价值。
 * 3. 认识 @TransactionalEventListener：把"发邮件"推迟到事务提交之后。
 *
 * 【阅读顺序】
 * 类注解 -> onUserCreated -> 类尾的事务边界说明。
 *
 * 【观察点】
 * - ★ @EventListener 的匹配规则：按方法参数的运行时类型匹配（支持泛型）。
 *   一个方法可以监听多个事件（参数写成父类型），也可以用 @EventListener({A.class, B.class}) 显式指定。
 *   同一次发布只有一个参数时，还可以写 @EventListener(classes = XxxEvent.class)。
 * - ★ 监听器必须是 Spring Bean（这里靠 @Component），否则永远不会被调用 —— 常见坑。
 * - ★ 同步执行的副作用：publishEvent 是在 create() 的事务里同步调用的，
 *   如果这里直接发邮件（几百毫秒的网络 IO），会把数据库事务拖长、占着连接不放。
 *   所以本类只做"转交"：把耗时动作丢给 @Async 的 AsyncTaskService。
 * - ★ 事务边界问题（重点）：
 *   现在监听器在"事务尚未提交"时执行。如果邮件发送成功但随后事务回滚（比如后面又抛异常），
 *   就会出现"用户没创建成功，欢迎邮件却发出去了"的脏数据。
 *   正确做法是把 @EventListener 换成 @TransactionalEventListener(phase = AFTER_COMMIT)：
 *     - 监听器被注册为"事务同步器"，事务提交后才触发；
 *     - 事务回滚时默认不执行（可用 fallbackExecution = true 让无事务场景也执行）；
 *     - 此时已无事务，任何写库操作都要自己开新事务（@Transactional(propagation = REQUIRES_NEW)）。
 *   注意：AFTER_COMMIT 的监听器里抛异常，不会回滚已提交的事务，只能记日志 + 补偿。
 * - 多个监听器的顺序：可用 @Order 控制；不加则顺序不确定（同一事件有多个消费者时要注意）。
 */
@Component
public class UserEventListener {

    private static final Logger log = LoggerFactory.getLogger(UserEventListener.class);

    /** 异步任务服务：负责真正的"慢动作"（发邮件） */
    private final AsyncTaskService asyncTaskService;

    public UserEventListener(AsyncTaskService asyncTaskService) {
        this.asyncTaskService = asyncTaskService;
    }

    /**
     * 订阅 UserCreatedEvent。
     * <p>
     * 方法名随意（不像 Controller 那样影响路由），参数类型才是"订阅关系"的唯一依据。
     * 返回值会被忽略（除非方法上有 @Async 并返回 Future，那种场景能拿到结果）。
     */
    @EventListener
    public void onUserCreated(UserCreatedEvent event) {
        log.info("[事件] 收到 UserCreatedEvent: userId={}, name={}, email={}",
                event.userId(), event.name(), event.email());

        // 转交给 @Async 方法：mail 发送放到独立线程，不阻塞注册接口的响应
        asyncTaskService.sendWelcomeEmail(event.userId(), event.name(), event.email());
    }
}
