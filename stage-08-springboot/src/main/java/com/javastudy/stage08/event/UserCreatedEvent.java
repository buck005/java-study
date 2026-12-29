package com.javastudy.stage08.event;

/**
 * 用户创建事件：一个纯粹的"事件数据"，不含任何逻辑。
 *
 * 【本节目标】
 * 1. 理解观察者模式（发布-订阅）在 Spring 里的落地方式。
 * 2. 理解事件对象为什么应该是不可变的。
 *
 * 【阅读顺序】
 * record 头 -> 三个组件 -> 谁发布它（UserServiceImpl.create）、谁监听它（UserEventListener）。
 *
 * 【观察点】
 * - ★ 用 record 而不是普通 class：record 的字段天然 private final，
 *   只有访问器方法（userId() 而不是 getUserId()），没有 setter，天生不可变。
 *   事件对象在多线程里被广播，可变对象会带来难以复现的并发问题。
 * - ★ Spring 4.2 起，事件不再必须继承 ApplicationEvent：
 *   任意 POJO（包括 record）都能作为事件发布，Spring 用 ResolvableType 精确匹配监听器。
 *   老写法 `class UserCreatedEvent extends ApplicationEvent` 现在只在对老版本兼容时才需要。
 * - ★ 事件里只放"必要且不可变"的数据：一般是 id + 少量字段，而不是整个 User 实体。
 *   如果监听器需要更多数据，让它自己按 id 查库 —— 这样避免"事件把过期数据带进新事务"。
 * - ★ 事件是同步的、进程内的：publishEvent 会在当前线程依次调用所有监听器，
 *   监听器抛异常会连带影响发布方（除非用 @Async 或 ErrorHandler）。
 *   想要"事件丢了也不影响主流程"，就上消息队列（RabbitMQ/RocketMQ/Kafka）。
 * - 前端对照：等价于 `eventBus.emit('user-created', payload)` 与 `eventBus.on(...)`，
 *   或者浏览器里的 `dispatchEvent(new CustomEvent(...))`。
 *
 * @param userId 新用户 id
 * @param name   用户名
 * @param email  邮箱，用于发送欢迎邮件
 */
public record UserCreatedEvent(Long userId, String name, String email) {
}
