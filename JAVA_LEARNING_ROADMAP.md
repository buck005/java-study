# Java 学习路线（前端工程师转型版）

> 目标读者：有前端开发经验（JavaScript / TypeScript / Vue / React），希望系统掌握 Java，从语言基础一路走到 Spring 框架与后端工程化。
> 定位：**Java 后端 Web 开发主线**（Spring Boot 为核心），微服务与大数据作为进阶分支。
> 本文只做路线规划，**暂不写代码**。路线确认后再按阶段建立工程、动手实现。

---

## 0. 使用说明

### 学习原则

1. **一个阶段一验收**：每个阶段末尾都有「验收标准」，做不出来就不进入下一阶段。
2. **代码跟着路线走**：确认路线后，每个阶段对应工程里的一个 Maven 模块（`stage-01-basic`、`stage-08-spring-boot` …），方便回看与复盘。
3. **不做无效抄写**：语法看一遍即可，重点投入在「集合 / 并发 / JVM 内存模型 / Spring IoC 与 AOP / SQL 与索引」这几处真正的分水岭。
4. **以项目驱动收尾**：最后必须有一个可运行、可部署、有接口文档的完整后端项目，而不是一堆零散 demo。

### 阶段总览

| 阶段 | 主题 | 关键产出 |
| --- | --- | --- |
| 阶段 0 | 环境与工具链 | 可运行的 JDK + IDEA + Maven + Git 工程 |
| 阶段 1 | Java 语法基础 | 能读写基本程序结构、流程控制、数组与方法 |
| 阶段 2 | 面向对象 | 类/接口/继承/多态/封装/抽象类/内部类 |
| 阶段 3 | 核心类库 | 字符串、集合、泛型、异常、日期、IO/NIO |
| 阶段 4 | 并发与 JVM 基础 | 线程、线程池、锁、内存模型、GC、类加载 |
| 阶段 5 | 现代 Java 特性 | Lambda、Stream、Optional、Record、虚拟线程 |
| 阶段 6 | 数据库与持久化 | MySQL + SQL + JDBC + MyBatis / MyBatis-Plus |
| 阶段 7 | Web 与 HTTP 基础 | Servlet、Tomcat、REST、JSON、日志、Maven 多模块 |
| 阶段 8 | Spring 全家桶 | IoC/DI、AOP、Spring MVC、Spring Boot 3 |
| 阶段 9 | 中间件与工程化 | Redis、消息队列、Security/JWT、测试、Docker |
| 阶段 10 | 微服务（进阶） | Spring Cloud、注册中心、网关、链路追踪 |
| 阶段 11 | 综合实战项目 | 前后端分离的完整业务系统 |
| 阶段 12 | 进阶方向 | 源码、性能调优、分布式、其他生态 |

---

## 1. 你的起点：前端经验迁移表

有前端基础是明显优势，但 Java 的心智模型有几处必须重建。建议先把这张表读一遍，学习时反复对照。

| 概念 | 前端（JS/TS） | Java | 需要注意 |
| --- | --- | --- | --- |
| 类型系统 | 动态 / TS 编译期擦除 | 静态强类型，运行时保留 | 泛型会擦除，但类型检查严格 |
| 对象模型 | 原型链 | 类 + 单继承 + 多接口 | 没有 `prototype`，一切基于 class |
| 函数 | 一等公民、闭包 | 方法不是一等公民，用函数式接口/方法引用 | `@FunctionalInterface` |
| 异步 | 事件循环 + Promise/async | 多线程 + `CompletableFuture` | 阻塞模型，不是单线程事件循环 |
| 包管理 | npm / pnpm | Maven / Gradle | `pom.xml` ≈ `package.json` |
| 依赖注入 | 手写或框架少见 | Spring IoC 是核心范式 | 必须理解「容器管理对象」 |
| 相等比较 | `===` / `Object.is` | `==`（引用/值）与 `equals()` | 字符串比较必须用 `equals` |
| 空值 | `null` / `undefined` | `null` + `NullPointerException` | `Optional` 与注解校验 |
| 构建产物 | bundle（webpack/vite） | jar / war（可执行 jar） | 内嵌 Tomcat |
| 接口调用 | fetch / axios | RestTemplate / WebClient / Feign | 服务间调用概念 |

---

## 2. 阶段 0：环境与工具链

### 学习内容

- JDK 版本选择：**JDK 21 LTS（推荐，生态最稳）**，或 JDK 25 LTS（想尝新可选）；理解 LTS 与 EA 的区别。
- 安装与验证：`java -version`、`javac`、`JAVA_HOME`。
- IDE：IntelliJ IDEA（社区版足够），常用快捷键、Debug 断点、条件断点、Evaluate。
- 构建工具：Maven 的坐标（groupId / artifactId / version）、`pom.xml`、依赖作用域、生命周期（clean / compile / test / package / install）、私服与镜像源配置。
- 版本控制：Git 分支、`.gitignore`（`target/`、`.idea/` 例外处理）。
- 编码规范：命名、包结构、注释（Javadoc）、阿里巴巴 Java 开发手册速览。

### 验收标准

- 能用命令行编译并运行一个 `HelloWorld`，能解释 `javac` 与 `java` 各自做了什么。
- 能用 Maven 创建一个工程并成功 `mvn package`。
- 能说明 jar 与 war 的区别。

### 常见坑（前端视角）

- 不要把 `node_modules` 思维套到 Maven 本地仓库（`~/.m2`）；依赖冲突要靠 `mvn dependency:tree` 排查。

---

## 3. 阶段 1：Java 语法基础

### 学习内容

- 程序结构：包（package）、类、`main` 方法、编译与运行流程。
- 变量与数据类型：8 种基本类型、字面量、类型转换（自动/强制）、`var`（局部变量类型推断）。
- 运算符：算术、关系、逻辑、位运算、三元表达式、`instanceof`（含模式匹配）。
- 流程控制：`if / switch`（含 switch 表达式）、`for / while / do-while`、`break / continue / label`。
- 数组：一维/二维、长度、遍历、`Arrays` 工具类、数组与集合的区别。
- 方法：参数传递（**Java 只有值传递**）、重载、可变参数、返回值、递归。
- 字符串入门：`String` 不可变性、字符串常量池、`StringBuilder / StringBuffer`。
- 输入输出：`Scanner`、`System.out` 格式化输出。
- 作用域与生命周期、`static` 基础。

### 验收标准

- 能手写冒泡/选择排序、二分查找、斐波那契（递归 + 迭代）。
- 能解释 `String s = "a" + "b"` 在编译期发生了什么。
- 能说清「值传递」对基本类型和引用类型的不同表现。

---

## 4. 阶段 2：面向对象（重点）

### 学习内容

- 类与对象：成员变量、成员方法、构造器、`this`、对象内存布局概念。
- 封装：访问修饰符（`private / default / protected / public`）、getter/setter、JavaBean 规范。
- 继承：`extends`、方法重写（`@Override`）、`super`、单继承限制。
- 多态：向上转型、动态绑定、为什么「面向接口编程」。
- 抽象类 vs 接口：默认方法、静态方法、`sealed` 类（JDK 17+）。
- `Object` 方法：`equals`、`hashCode`、`toString`、`getClass`、`clone` 的约定（equals/hashCode 契约必考）。
- 内部类：成员内部类、静态内部类、局部内部类、匿名内部类（→ Lambda 的前身）。
- 枚举：`enum` 的本质、带字段/方法的枚举、`EnumMap / EnumSet`。
- 注解入门：元注解、自定义注解、反射读取注解。
- 反射：`Class`、`Method`、`Field`、`Constructor`，为什么框架离不开反射。
- 包与模块：包命名规范、`module-info.java` 概念（了解即可）。

### 验收标准

- 能设计一个「接口 + 多实现 + 工厂」的小结构，并解释为什么不用 `if-else` 堆实现。
- 能正确重写 `equals` 与 `hashCode`，并说明只重写其一的后果。
- 能用反射调用一个私有方法（说明其代价）。
- 能解释 `static` 成员属于类而非对象，以及可能的线程安全问题。

### 常见坑

- `==` 比较对象比较的是引用地址；包装类缓存（`Integer` -128~127）导致的「相等陷阱」。

---

## 5. 阶段 3：核心类库

### 5.1 字符串与常用类

- `String` 常用 API、`intern()`、编码（UTF-8 / GBK）与乱码成因。
- `StringBuilder / StringBuffer` 的选择。
- 包装类与自动装箱拆箱、缓存机制、`BigDecimal`（金额计算必须用它）。
- `Math / Random / SecureRandom`、`UUID`。
- 日期时间 API：`LocalDate / LocalDateTime / Instant / Duration / Period / DateTimeFormatter`（**不要用** `Date` + `SimpleDateFormat` 写新代码，但要看懂老代码）。

### 5.2 集合框架（重点）

- 体系结构：`Collection` → `List / Set / Queue`，`Map` 独立分支。
- `ArrayList` vs `LinkedList`：底层结构、随机访问、扩容机制。
- `HashMap`：哈希扰动、数组+链表+红黑树、扩容、为什么线程不安全；`LinkedHashMap`、`TreeMap`。
- `HashSet` 与 `HashMap` 的关系；`ConcurrentHashMap` 初识。
- 遍历方式与迭代器、`ConcurrentModificationException` 成因。
- `Collections` 工具类、`Comparator` / `Comparable`。
- 性能对照：何时用数组、`ArrayList`、`HashMap`、`TreeMap`。

### 5.3 泛型

- 泛型类 / 泛型方法 / 泛型接口、通配符 `? extends` / `? super`（PECS 原则）。
- 类型擦除、桥方法、为什么不能 `new T()`、泛型与数组的冲突。

### 5.4 异常体系

- `Throwable` → `Error / Exception` → `RuntimeException`。
- 受检异常 vs 非受检异常、`try-catch-finally`、try-with-resources、异常链、自定义异常。
- 何时捕获、何时抛出、何时包装；日志与异常的正确配合（不要 `printStackTrace`）。

### 5.5 IO / NIO

- `File`、字节流 vs 字符流、缓冲流、转换流、对象序列化（`Serializable`、`serialVersionUID`）。
- `Path / Files / Paths`（NIO.2）、`Files.walk`、文件复制与删除。
- `InputStream / OutputStream` 与 `Reader / Writer` 的选择。
- NIO 三件套：`Channel / Buffer / Selector` 概念（为理解 Netty / Tomcat 打底）。

### 验收标准

- 能画出 `HashMap` 的结构图并解释 put 的流程。
- 能说出 `ArrayList` 扩容规则与 `HashMap` 扩容规则。
- 能写出一个「泛型 + 通配符」的方法签名并解释 PECS。
- 能用一个 try-with-resources 正确关闭流。
- 能解释为什么金额用 `BigDecimal` 而不是 `double`。

---

## 6. 阶段 4：并发编程与 JVM 基础（分水岭）

### 6.1 并发编程

- 进程 vs 线程、Java 线程模型、`Thread` 与 `Runnable` / `Callable`。
- 线程生命周期、`sleep / join / interrupt / yield`。
- 线程安全三要素：原子性、可见性、有序性。
- `synchronized`（对象锁/类锁、锁升级概念）、`volatile`（可见性 + 禁止重排）。
- `ReentrantLock`、`Condition`、`ReadWriteLock`、`StampedLock`（了解）。
- `ThreadLocal`：原理、内存泄漏（`remove()` 必写）。
- 线程池：`ThreadPoolExecutor` 七大参数、拒绝策略、`Executors` 的坑。
- 并发工具：`CountDownLatch`、`CyclicBarrier`、`Semaphore`、`Atomic` 系列、`LongAdder`。
- 并发容器：`ConcurrentHashMap`、`CopyOnWriteArrayList`、`BlockingQueue`。
- `CompletableFuture`：链式编排、异常处理（对照前端 Promise）。
- JDK 21 虚拟线程：适用场景与限制。
- JMM（Java 内存模型）、`happens-before` 规则。

### 6.2 JVM 基础

- JVM 运行时内存区域：堆、方法区/元空间、虚拟机栈、本地方法栈、程序计数器。
- 对象创建过程、对象内存布局、逃逸分析概念。
- 垃圾回收：可达性分析、分代收集、常见收集器（Serial / Parallel / CMS / G1 / ZGC）对比。
- 类加载机制：双亲委派、类加载过程、打破双亲委派的场景。
- 常用排查命令：`jps / jstack / jmap / jstat`，了解 `jcmd`、`Arthas`。
- 常见 OOM 类型与定位思路。

### 验收标准

- 能手写一个会死锁的示例，并说明如何避免。
- 能解释 `volatile` 与 `synchronized` 的区别与适用场景。
- 能根据业务场景（CPU 密集 / IO 密集）设置合理的线程池参数。
- 能说明 `HashMap` 在并发下可能出现的具体问题。
- 能用 `jstack` 定位一个线程阻塞/死锁问题。

---

## 7. 阶段 5：现代 Java 特性（JDK 8 → 21）

### 学习内容

- Lambda 表达式与函数式接口（`Function / Consumer / Supplier / Predicate`）。
- 方法引用、构造器引用。
- Stream：`filter / map / flatMap / sorted / distinct / reduce / collect`、`Collectors`、并行流注意事项。
- `Optional`：正确用法与反模式（不要用它做字段/参数）。
- 新语法：`var`、`switch` 表达式、文本块、`record`、`sealed` 接口、模式匹配 `instanceof`。
- 接口默认方法与静态方法。
- 常用新 API：`List.of / Map.of`、`Stream.toList()`、`Files.readString`。

### 验收标准

- 能把一段 for 循环 + if 的代码改写成 Stream 链式写法，并解释可读性与性能取舍。
- 能用 `record` 替代一个纯数据 DTO。
- 能说清 `Optional` 的 `orElse` 与 `orElseGet` 的区别。

---

## 8. 阶段 6：数据库与持久化

### 8.1 MySQL 与 SQL

- 关系模型、表设计、主键/外键/唯一索引、范式与反范式取舍。
- SQL：DDL / DML / DQL / DCL，多表连接（inner / left / right）、子查询、聚合与分组、`having`。
- 索引：B+ 树结构、聚簇索引与二级索引、最左前缀、覆盖索引、索引失效场景。
- 事务：ACID、四种隔离级别、MVCC、幻读/不可重复读/脏读。
- 锁：行锁、表锁、间隙锁、死锁排查。
- 执行计划 `EXPLAIN` 解读、慢查询定位与优化思路。
- 分页（`limit` 深分页问题）、乐观锁/悲观锁。
- **练习题必须真写 SQL**：建库建表、造数据、写 20+ 条查询。

### 8.2 JDBC

- 驱动加载、`Connection / Statement / PreparedStatement / ResultSet`。
- SQL 注入原理与 `PreparedStatement` 防护。
- 事务控制（`setAutoCommit`、`commit / rollback`）。
- 连接池：HikariCP 配置与原理、连接泄漏排查。

### 8.3 ORM 框架

- MyBatis：`Mapper` 接口、XML 映射、`#{}` vs `${}`、动态 SQL（`if / foreach / choose`）、结果映射、一级/二级缓存、分页插件。
- MyBatis-Plus：`BaseMapper`、条件构造器、分页、逻辑删除、自动填充、代码生成器。
- JPA / Hibernate：与 MyBatis 的定位差异（了解，不必深挖）。
- 实体设计：`DO / DTO / VO / PO` 的职责划分与转换（MapStruct 了解）。

### 验收标准

- 能对一张百万级数据表写出走索引的分页查询，并用 `EXPLAIN` 证明。
- 能解释为什么 `#{}` 能防注入而 `${}` 不能。
- 能设计一个电商场景的 5~8 张核心表（用户、商品、订单、订单明细、库存…）并说明索引设计理由。

---

## 9. 阶段 7：Web 与 HTTP 基础

### 学习内容

- HTTP/HTTPS：请求方法、状态码、Header、Cookie / Session / Token 的区别、缓存控制、跨域（CORS）与前端联调。
- RESTful 设计规范：资源命名、幂等性、版本、统一响应结构、错误码设计。
- Servlet 规范：生命周期、`HttpServletRequest / Response`、过滤器 `Filter`、监听器 `Listener`；Tomcat 容器角色。
- JSON 序列化：Jackson 常用注解（`@JsonProperty / @JsonFormat / @JsonIgnore`）、日期与 Long 精度问题（前端大整数精度丢失）。
- 日志：SLF4J + Logback，日志级别、异步日志、MDC 追踪 traceId、日志规范（不要打印敏感信息）。
- Maven 多模块工程：`parent / common / api / service` 分层。
- 接口调试：Postman / curl / Apifox；OpenAPI（Swagger）文档生成。
- 基础安全：XSS、CSRF、SQL 注入、文件上传漏洞的防护思路。

### 验收标准

- 能手写一个 Servlet 提供 JSON 接口，并说明请求到响应的完整链路。
- 能设计一套统一响应体与全局错误码。
- 能解释 Cookie / Session / JWT 的差异与适用场景。

---

## 10. 阶段 8：Spring 全家桶（核心）

### 10.1 Spring 核心

- Spring 解决了什么问题（对比手写 Servlet 的痛点）。
- IoC 与 DI：容器、Bean 定义、`@Component / @Service / @Repository / @Controller`、`@Configuration + @Bean`。
- Bean 生命周期、作用域（singleton / prototype / request / session）、循环依赖与三级缓存。
- 自动装配原理：`@SpringBootApplication`、`@EnableAutoConfiguration`、`spring.factories` / `AutoConfiguration.imports`。
- 条件装配：`@ConditionalOnClass` 等。
- AOP：切面、切点、通知类型、动态代理（JDK Proxy vs CGLIB）、事务失效的经典场景。
- 声明式事务：`@Transactional` 传播行为、隔离级别、只读事务、回滚规则。
- 事件机制、`@Async`、定时任务 `@Scheduled`。

### 10.2 Spring MVC

- 请求映射、参数绑定（`@PathVariable / @RequestParam / @RequestBody / @ModelAttribute`）、返回值处理。
- 参数校验：`@Valid` + Jakarta Validation（`@NotNull / @NotBlank / @Size / @Pattern`）、分组校验、自定义校验注解。
- 全局异常处理：`@RestControllerAdvice` + 自定义业务异常。
- 拦截器 `HandlerInterceptor` 与过滤器 `Filter` 的区别与执行顺序。
- 文件上传下载、静态资源、跨域配置。
- 统一响应封装、统一日志切面、幂等处理思路。

### 10.3 Spring Boot 3

- 起步依赖、自动配置、配置文件（`application.yml`）、多环境 profile、配置优先级。
- 打包与运行：可执行 jar、内嵌 Tomcat、`spring-boot-maven-plugin`。
- Actuator 健康检查与监控端点。
- 与前端联调的常见问题：跨域、日期格式、Long 精度、文件上传大小限制、接口超时。
- Spring Boot 版本选择：3.x（稳定，JDK 17+）为主；4.x 作为新版本了解。

### 验收标准

- 能不看教程从零搭一个 Spring Boot 工程，实现 CRUD + 分页 + 参数校验 + 全局异常 + 统一响应。
- 能解释 `@Autowired` 的注入过程与循环依赖的处理方式。
- 能写出一个基于注解的 AOP 日志切面，并说明为什么同类内部调用会导致事务/切面失效。
- 能说明 Spring Boot 自动配置的加载流程。

---

## 11. 阶段 9：中间件与工程化能力

### 11.1 Redis

- 五种基本数据类型与典型业务场景（缓存、计数、排行榜、分布式锁、Session 共享）。
- 过期策略、内存淘汰策略、持久化（RDB / AOF）。
- 缓存三大问题：穿透、击穿、雪崩及解决方案。
- 缓存与数据库一致性策略（先删缓存还是先写库）。
- 分布式锁：`SETNX + 过期时间`、Redisson、看门狗机制。
- Spring Data Redis / `RedisTemplate`、序列化配置。
- 布隆过滤器、限流（令牌桶/滑动窗口）思路。

### 11.2 消息队列（选一个深入）

- 选型对比：RabbitMQ / Kafka / RocketMQ。
- 核心概念：生产者、消费者、队列/分区、确认机制、重试、死信队列。
- 典型场景：异步解耦、削峰填谷、最终一致性。
- 幂等消费、消息丢失与重复的应对。

### 11.3 认证授权

- Session / Token / JWT 的落地方式。
- Spring Security 基础：过滤器链、`UserDetailsService`、密码加密（BCrypt）。
- RBAC 权限模型：用户-角色-权限表设计、接口级权限控制。
- JWT 无状态认证 + Redis 黑名单/续期方案。

### 11.4 测试与质量

- JUnit 5、断言库、参数化测试。
- Mockito 打桩、`@SpringBootTest`、`MockMvc` 接口测试。
- 测试分层：单元测试 / 集成测试 / 接口测试。
- 代码质量：Checkstyle / SpotBugs / SonarLint（至少装一个）。
- 接口文档与自动化：OpenAPI、Apifox/JMeter 简单压测。

### 11.5 部署与运维基础

- Linux 常用命令、`ssh`、`systemd`、`journalctl` 看日志。
- Nginx 反向代理、动静分离、负载均衡。
- Docker：镜像与容器、Dockerfile、`docker compose` 起 MySQL + Redis + 应用。
- CI/CD 概念：Git 分支策略、流水线（了解 GitHub Actions / Jenkins）。
- 生产环境要点：日志落盘与切割、JVM 参数、健康检查、灰度与回滚思路。

### 验收标准

- 能用 Redis 实现一个带过期时间与续期的分布式锁，并说明边界问题。
- 能设计一套 JWT + RBAC 的权限方案并落地到接口。
- 能为 Service 层写单元测试，为 Controller 写 MockMvc 测试。
- 能用 Docker Compose 一键起一套「应用 + MySQL + Redis」环境。

---

## 12. 阶段 10：微服务（进阶，可选）

> 前提：阶段 8、9 已能独立完成单体项目。**不建议初学阶段直接上微服务。**

- 微服务拆分原则、领域边界（DDD 概念了解）、单体到微服务的演进代价。
- Spring Cloud 组件概览：注册中心（Nacos / Eureka）、配置中心、网关（Gateway）、负载均衡（LoadBalancer）、熔断限流（Sentinel / Resilience4j）、声明式调用（OpenFeign）。
- 分布式事务：2PC、TCC、Saga、本地消息表、Seata（重点理解思路与代价）。
- 分布式 ID：雪花算法、号段模式。
- 链路追踪：Sleuth/Micrometer Tracing + Zipkin/SkyWalking。
- 服务治理：灰度、限流、降级、超时与重试策略。
- 分布式缓存与分库分表（ShardingSphere 了解）。

### 验收标准

- 能画出「用户服务 + 商品服务 + 订单服务」的调用链路图，并说明每个组件解决什么问题。
- 能解释为什么本地事务在跨服务场景失效，并给出两种可行方案。

---

## 13. 阶段 11：综合实战项目（必须完成）

建议三个递进项目，全部放在本仓库的不同模块中：

### 项目 A：控制台工具（阶段 1~5 后）

- 需求：命令行版「个人记账 / 图书管理」，数据先用内存集合，再用文件持久化。
- 目的：把语法、面向对象、集合、异常、IO 串起来。
- 产出：可运行的 jar，`java -jar` 启动。

### 项目 B：单体 REST 后端（阶段 6~8 后）

- 需求：后台管理系统 API（用户、角色、菜单/权限、字典、操作日志）。
- 技术：Spring Boot + MySQL + MyBatis-Plus + Redis + JWT + 参数校验 + 全局异常 + 统一响应 + Swagger。
- 目的：吃透 CRUD 全链路与工程规范。
- 产出：接口文档 + Postman/Apifox 集合 + SQL 脚本。

### 项目 C：完整业务系统（阶段 9 后）

- 需求：从下面任选一个，做到「可部署、可演示」：
  - 内容社区（文章、评论、点赞、关注、消息通知）
  - 电商简化版（商品、购物车、订单、库存扣减、支付回调模拟）
  - 在线考试（题库、组卷、答题、判分、统计）
- 技术要求：缓存设计、异步任务、定时任务、文件上传、分页与搜索、接口鉴权、Docker 部署、接口压测报告。
- 前端：可以复用你的前端能力做一个简单管理端（Vue/React），但**重点在后端**。
- 产出：README（架构图 + 表设计 + 接口清单 + 部署说明）、可运行的 compose 环境。

---

## 14. 阶段 12：进阶方向（按兴趣选择）

- **源码深入**：Spring IoC/AOP 源码、MyBatis 源码、JDK 集合与并发源码。
- **性能与稳定性**：JVM 调优、GC 日志分析、Arthas 实战、压测与容量评估。
- **分布式纵深**：分布式锁、分布式事务、消息中间件原理、分库分表。
- **云原生**：Kubernetes、Service Mesh、Serverless、GraalVM 原生镜像。
- **数据方向**：大数据生态（Hadoop / Spark / Flink）、数据仓库。
- **其他生态**：Netty（高性能网络）、Android、Kotlin、Quarkus/Micronaut。

---

## 15. 前端转 Java 的 12 个高频踩坑点

1. `String` 比较用 `equals`，不要用 `==`。
2. 包装类 `==` 有缓存区间陷阱，统一用 `equals` 或拆箱比较。
3. Java 只有值传递，对象传的是引用副本，方法内重新赋值不影响外部。
4. 数组长度固定，动态集合用 `List`；`Arrays.asList` 返回的列表不可增删。
5. `HashMap` 的 key 必须正确实现 `equals` + `hashCode`。
6. 遍历集合时删除元素要用迭代器 `remove`。
7. 受检异常必须处理或声明，不能像 JS 一样忽略。
8. `finally` 里不要 `return`，会吞掉异常/覆盖返回值。
9. 金额、比例用 `BigDecimal`，别用 `double`。
10. 日期统一用 `java.time`，前后端交互明确时区与格式。
11. Spring 中同类方法内部调用会导致 `@Transactional`、`@Async`、AOP 失效。
12. `Long` 主键返回前端会精度丢失，需转 `String` 或配置序列化。

---

## 16. 自测题库（每阶段抽 3 题，能讲清即过关）

- 阶段 1~2：`String` 为什么不可变？`equals` 与 `hashCode` 的契约是什么？
- 阶段 3：`HashMap` 为什么容量是 2 的幂？`ArrayList` 扩容多少倍？
- 阶段 4：`volatile` 能保证原子性吗？线程池核心线程数与队列如何配合？
- 阶段 4：`ThreadLocal` 为什么会内存泄漏？JDK 21 虚拟线程适合什么场景？
- 阶段 5：Stream 的惰性求值体现在哪里？并行流为什么慎用？
- 阶段 6：什么情况下索引会失效？MVCC 如何避免不可重复读？
- 阶段 7：`Filter` 与 `Interceptor` 的区别？跨域为什么会先发 `OPTIONS`？
- 阶段 8：Bean 生命周期有哪些扩展点？`@Transactional` 失效的常见原因？
- 阶段 8：Spring Boot 自动配置是怎么生效的？
- 阶段 9：缓存穿透/击穿/雪崩分别怎么解决？如何保证缓存与数据库一致？
- 阶段 10：为什么需要注册中心与网关？分布式事务有哪些取舍？

---

## 17. 学习资源建议

- **官方文档优先**：Oracle Java Tutorials、Spring 官方 Guides / Reference、MyBatis 官网、MySQL 官方手册、Redis 官方文档。
- **书**：《Java 核心技术 卷 I》《Effective Java（第 3 版）》《深入理解 Java 虚拟机》《MySQL 实战 45 讲》《Spring 实战（第 6 版）》。
- **实践**：LeetCode 简单/中等题用 Java 刷 30~50 道（练语法与集合）；官方 Spring Guides 逐个跑通。
- **规范**：《阿里巴巴 Java 开发手册》。

---

## 18. 待确认事项（确认后开始写代码）

请确认以下几点，我据此建立工程骨架并开始第一阶段实操：

1. **目标方向**：确认是「Java 后端 Web（Spring Boot）」主线？（若想走大数据 / Android，路线需调整）
2. **JDK 与框架版本**：JDK 21 + Spring Boot 3.x（推荐稳定），还是 JDK 25 + Spring Boot 4.x（尝新）？
3. **数据库**：本机装 MySQL 8，还是先用 Docker Compose 起 MySQL + Redis？
4. **工程组织**：按阶段拆成多个 Maven 模块（推荐，便于复盘），还是单模块逐步演进？
5. **节奏偏好**：每阶段「先讲知识点 + 小练习」，还是「直接给项目任务，边做边补知识」？
6. **前端联动**：实战项目是否需要我同时准备一个简单的前端管理端用于联调？

> 你确认（或修改）以上内容后，我会先搭好工程骨架与目录结构，再从「阶段 0 + 阶段 1」开始写代码与练习。
