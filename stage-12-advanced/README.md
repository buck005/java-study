# 阶段 12：进阶方向（长期）

本阶段没有固定代码，按兴趣挑一条主线深入。每条主线给出「入口 + 验收方式」，避免无效刷视频。

## 方向一：源码深入

| 目标 | 入口 | 验收 |
| --- | --- | --- |
| Spring IoC 容器启动流程 | `AnnotationConfigApplicationContext` → `refresh()` 十二步 | 能画出 Bean 从定义到销毁的关键扩展点 |
| 循环依赖三级缓存 | `DefaultSingletonBeanRegistry` | 能解释为什么构造器注入的循环依赖解决不了 |
| AOP 代理创建时机 | `AbstractAutoProxyCreator` | 能解释「同类调用事务失效」在源码中的位置 |
| MyBatis 执行流程 | `SqlSession` → `Executor` → `StatementHandler` | 能说出一次查询经过哪些组件 |
| HashMap / ConcurrentHashMap | JDK 源码 | 能解释扩容与并发扩容的协作机制 |

## 方向二：性能与稳定性

- JVM 调优：堆/栈参数、GC 日志阅读、G1 与 ZGC 的取舍
- 工具：`jstack`、`jmap`、`jstat`、Arthas（`watch`、`trace`、`profiler`）
- 压测：JMeter / wrk，产出 QPS、P99、错误率与瓶颈结论
- 验收：能对一个「CPU 飙高」或「内存泄漏」的现场给出完整排查路径

## 方向三：分布式纵深

- 分布式锁（Redisson 看门狗）、分布式事务、消息中间件原理
- 分库分表（ShardingSphere）、读写分离
- 验收：能画出「一条写请求」在分库分表后的路由过程

## 方向四：云原生

- Docker → Kubernetes（Pod/Deployment/Service/Ingress）→ Helm
- GraalVM 原生镜像：启动速度与内存收益、限制条件
- 验收：能把阶段 11 的项目部署到 K8s 并完成滚动更新

## 方向五：其他生态

- Netty（高性能网络）、Kotlin、Quarkus/Micronaut、大数据（Flink/Spark）、Android

## 学习建议

1. **一次只挑一条主线**，其余保持了解即可。
2. 每条主线都要有「可验证的产出」（一张图、一份排查记录、一个 demo），否则容易停在「看过」。
3. 每隔一段时间回看阶段 4（并发/JVM）与阶段 6（SQL/索引），这两块是所有进阶方向的地基。
