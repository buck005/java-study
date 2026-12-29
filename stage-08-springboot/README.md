# 阶段 8：Spring 全家桶（Spring Boot 3.5 + Spring MVC + MyBatis + AOP）

> 面向前端工程师：用「Express 路由 + 中间件 + 依赖注入容器」的心智模型理解 Spring。
> 本阶段不再手写 Servlet，而是用 Spring Boot 把企业级项目里真正会用到的一整套能力串起来：
> IoC/DI、REST 接口、参数校验、全局异常、拦截器、AOP、事务、事件、异步、定时任务。
>
> **零外部依赖**：数据库用 H2 内存库，启动时自动建表插数据，不需要你本机装 MySQL。
> 一条 `mvn spring-boot:run` 就能跑起来，用 curl 或浏览器立刻验证。

## 学习目标

1. 能说清 `@SpringBootApplication` 拆开是哪三个注解，以及「自动配置」到底自动了什么。
2. 能解释 IoC 与 DI 的关系（控制反转是思想，依赖注入是实现手段），并说出构造器注入为什么优于字段注入。
3. 能用 Spring MVC 写出符合 REST 规范的 CRUD，清楚 `@PathVariable / @RequestParam / @RequestBody` 各从报文哪里取值。
4. 会用 Jakarta Validation 做声明式参数校验，并用 `@RestControllerAdvice` 把所有异常收敛成统一响应体。
5. 会用 MyBatis 注解方式写 SQL，理解 `#{}` 与 `${}` 的安全差异、`@Options(useGeneratedKeys)` 的作用。
6. 能解释 `@Transactional` 的代理实现原理，并列举至少 4 种事务失效场景。
7. 能用 AOP 写一个「方法耗时日志」切面，并解释 JDK 动态代理与 CGLIB 的区别、自调用为什么会失效。
8. 会用 Spring 事件（`ApplicationEventPublisher` + `@EventListener`）解耦业务，知道 `@TransactionalEventListener` 解决什么问题。
9. 会用 `@Async` 与 `@Scheduled`，并知道默认线程池的坑在哪。
10. 能独立把 H2 换成 MySQL，并列出迁移时必查的检查项。

## 文件导读

| 文件 | 讲什么 | 阅读顺序 |
| --- | --- | --- |
| `pom.xml` | 为什么 parent 换成 `spring-boot-starter-parent`、每个 starter 各带来什么、`<relativePath/>` 的作用 | 1 |
| `Stage08Application.java` | `@SpringBootApplication` = `@Configuration` + `@EnableAutoConfiguration` + `@ComponentScan`；`@MapperScan`/`@EnableAsync`/`@EnableScheduling` 三个开关 | 2 |
| `common/Result.java` | 统一响应体 `{code,message,data}` 与 `ok/fail` 静态工厂 | 3 |
| `common/ErrorCode.java` | 错误码枚举：code 给程序、message 给人 | 4 |
| `common/BizException.java` | 业务异常为什么必须继承 `RuntimeException`（受检异常默认不回滚事务） | 5 |
| `common/GlobalExceptionHandler.java` | `@RestControllerAdvice` 分别处理 5 类异常；日志打全、响应给少 | 6 |
| `entity/User.java` | 实体与表字段的映射（下划线转驼峰）、`@JsonFormat` 控制时间格式 | 7 |
| `dto/UserCreateRequest.java` | `@NotBlank/@Email/@Min/@Max` 声明式校验；为什么不用实体接请求体；校验分组概念 | 8 |
| `dto/UserUpdateRequest.java` | PUT 全量替换语义；创建/更新为什么要用两个 DTO | 9 |
| `dto/UserQuery.java` | 分页参数边界修正（page/size/keyword）、`offset()` 换算、`@RequestParam` 与对象绑定的两种写法 | 10 |
| `dto/PageResult.java` | 泛型分页结果 `{total,page,size,list}`；为什么要回传修正后的 page/size | 11 |
| `mapper/UserMapper.java` | 注解写 SQL：`@Select/@Insert/@Update/@Delete/@Options`；`@Param` 的用处；`<script>` 动态 SQL；`#{}` vs `${}` | 12 |
| `service/UserService.java` | 面向接口编程的价值、分层边界（service 不认识 HTTP） | 13 |
| `service/impl/UserServiceImpl.java` | `@Transactional`（`rollbackFor`、`readOnly`）、重名校验、发事件；类尾列出事务失效 5 场景 | 14 |
| `controller/UserController.java` | RESTful 5 个接口；`@RestController` 与 `@ResponseBody`；`@Valid` 与 `@Validated` 的区别 | 15 |
| `controller/HelloController.java` | 最小可用接口、`@Value` 读配置与默认值、`Environment` 读 profile | 16 |
| `config/WebMvcConfig.java` | `WebMvcConfigurer` 注册拦截器 + CORS；为什么不要继承 `WebMvcConfigurationSupport` | 17 |
| `interceptor/AuthInterceptor.java` | `preHandle` 校验 `X-Token` 并直接写 401 JSON；拦截器与 Filter 的区别与执行顺序 | 18 |
| `annotation/LogExecution.java` | 自定义注解的 4 个元注解；注解本身不做事，处理者才做事 | 19 |
| `aop/LogAspect.java` | `@Around` 环绕通知、`proceed()` 必调必返回；JDK 动态代理 vs CGLIB；自调用失效原因 | 20 |
| `event/UserCreatedEvent.java` | 观察者模式；用 record 做不可变事件；Spring 4.2+ 事件不要求继承 `ApplicationEvent` | 21 |
| `listener/UserEventListener.java` | `@EventListener` 按参数类型订阅；事务提交后监听（`@TransactionalEventListener`）为什么更安全 | 22 |
| `async/AsyncTaskService.java` | `@Async` 的两个前提；默认线程池的无界队列/线程爆炸隐患；自定义线程池片段 | 23 |
| `schedule/ScheduledTasks.java` | `fixedRate` vs `fixedDelay` vs `cron`；集群重复执行、单线程阻塞等生产注意点 | 24 |
| `resources/application.yml` | 数据源、H2 控制台、SQL 初始化、MyBatis、自定义配置、日志级别 | 25 |
| `resources/schema.sql` / `resources/data.sql` | 建表与 10 条测试数据；H2(`MODE=MySQL`) 下哪些 MySQL 专有语法不能用 | 26 |
| `src/test/java/.../UserControllerTest.java` | `@SpringBootTest` + `@AutoConfigureMockMvc` 集成测试；断言分页与创建 | 27 |
| `practice/SpringBootPractice.md` | 6 个动手任务 + 4 个加分任务，每项都有目标与验收方式 | 28 |

## 启动与验证方式

### 前置条件

- JDK 21+：`java -version`
- Maven 3.9+：`mvn -v`
- 8080 端口空闲：`lsof -nP -iTCP:8080 -sTCP:LISTEN`（有输出先停掉）
- **不需要安装 MySQL**，第一次启动会联网下载依赖

### 启动

```bash
cd /Users/cloud/kingmac/web/java-study/stage-08-springboot

# 前台启动（Ctrl+C 停止）
mvn spring-boot:run

# 或者打包后运行
mvn -q clean package
java -jar target/stage-08-springboot-1.0.0.jar

# 换端口
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=9090
```

启动成功的标志（控制台最后几行）：

```
Tomcat started on port 8080 (http) with context path '/'
Started Stage08Application in 2.345 seconds (process running for 3.12)
[定时任务] 第 1 次心跳, 当前时间=2026-12-29T10:00:10
```

### H2 控制台

浏览器打开 <http://localhost:8080/h2-console>，按下表填写：

| 项 | 值 |
| --- | --- |
| Driver Class | `org.h2.Driver` |
| JDBC URL | `jdbc:h2:mem:javastudy` |
| User Name | `sa` |
| Password | 留空 |

> URL 里的 `DB_CLOSE_DELAY=-1`、`MODE=MySQL` 不用写进控制台，控制台连的是同一个内存库（同名即可）。

### curl 验证清单

```bash
BASE=http://localhost:8080
TOKEN='X-Token: javastudy-token-2026'

# 0) 健康检查（这个接口不需要 token，看 @Value 读到的配置）
curl -s "$BASE/api/hello?name=前端同学"

# 1) 分页查询（10 条初始数据，每页 3 条）
curl -s "$BASE/api/users?page=1&size=3" -H "$TOKEN"

# 2) 关键字搜索（按用户名模糊匹配）
curl -s "$BASE/api/users?keyword=张" -H "$TOKEN"

# 3) 详情
curl -s "$BASE/api/users/1" -H "$TOKEN"

# 4) 新增（会触发日志切面、事务、事件 -> 异步发欢迎邮件）
curl -s -X POST "$BASE/api/users" -H "$TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"新同学","email":"newbie@example.com","age":26}'

# 5) 修改（PUT 全量更新，status 必填）
curl -s -X PUT "$BASE/api/users/1" -H "$TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"张伟","email":"zhangwei2@example.com","age":29,"status":1}'

# 6) 删除
curl -s -X DELETE "$BASE/api/users/2" -H "$TOKEN"

# 7) 参数校验失败（400 + code=40001，message 里能看到具体字段错误）
curl -s -i -X POST "$BASE/api/users" -H "$TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"","email":"bad","age":200}'

# 8) 资源不存在（404 + code=40401）
curl -s -i "$BASE/api/users/999999" -H "$TOKEN"

# 9) 缺少 token（401）
curl -s -i "$BASE/api/users"

# 10) 名字重复（400 + code=40001）
curl -s -X POST "$BASE/api/users" -H "$TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"李娜","email":"lina2@example.com","age":24}'
```

### 跑测试

```bash
mvn test          # 或 mvn -Dtest=UserControllerTest test
```

## 核心概念讲解

### 1. IoC 与 DI（一句话版本）

**IoC（控制反转）是思想：对象的创建权从「自己 new」反转给「容器」；DI（依赖注入）是落地手段：容器把依赖「塞」进对象。**

```java
// 没有 IoC：自己造依赖，还得自己管单例、管初始化顺序
UserMapper mapper = new UserMapperImpl();
UserService service = new UserServiceImpl(mapper);

// 有 IoC：只声明"我需要什么"，谁给我、什么时候给我、给的是不是同一个，都由容器决定
public UserServiceImpl(UserMapper mapper, ApplicationEventPublisher publisher) { ... }
```

前端对照：`import { userService } from '@/services/user'` 是模块级单例，
Spring 容器就是那个「全局模块注册表 + 自动装配器」，只不过它还能做生命周期回调、AOP 代理、作用域管理。

### 2. Bean 的生命周期（按执行顺序）

```
1. 扫描：@ComponentScan 找到候选类（或 @Bean 方法）
2. 实例化：调用构造器 new 出对象（此时依赖还没注入）
3. 属性填充：按类型/名字注入依赖（构造器注入在步骤 2 就完成）
4. Aware 回调：BeanNameAware -> BeanFactoryAware -> ApplicationContextAware
5. BeanPostProcessor#postProcessBeforeInitialization（AOP 代理就在这附近织入）
6. @PostConstruct（jakarta.annotation）或 InitializingBean#afterPropertiesSet 或 init-method
7. BeanPostProcessor#postProcessAfterInitialization -> 得到一个可能被代理过的对象放进容器
8. 使用中……
9. @PreDestroy 或 DisposableBean#destroy 或 destroy-method（容器关闭时）
```

观察点：

- **单例默认**：整个容器只有一个实例；`@Scope("prototype")` 才是每次注入都 new。
  所以 **Bean 里不要放"请求态"的成员变量**（会串数据），要放请求数据就用方法参数或 `ThreadLocal`。
- **构造器注入时依赖已就绪**，字段注入则是在步骤 3 才赋值 —— 这也是构造器注入更安全的原因。
- **循环依赖**：A 依赖 B、B 依赖 A。Spring 用三级缓存能救「字段注入的单例」，但构造器注入的循环依赖直接启动失败。
  启动报 `BeanCurrentlyInCreationException` 时，正确做法是重构（抽第三个类），不是加 `@Lazy` 糊过去。
- 本工程里能被观察到的生命周期点：`UserServiceImpl` 的构造器（步骤 2/3）、
  `@PostConstruct` 可以自己加一个打印试试。

### 3. AOP 与事务失效场景

**AOP = 在方法调用前后插入逻辑，靠动态代理实现。`@Transactional` 本身就是一个 AOP 增强。**

一个请求经过本工程时的完整链路（注意各层的位置）：

```
浏览器
  -> Tomcat（Connector）
  -> Filter（Servlet 级，本工程未写，CORS 由 MVC 层处理）
  -> DispatcherServlet
     -> AuthInterceptor.preHandle（校验 X-Token）
     -> UserController（参数绑定、@Valid 校验）
        -> UserService 代理对象（事务增强 + 可能的自定义切面）
           -> LogAspect.around（@LogExecution 耗时日志）
           -> UserServiceImpl 真实方法（业务）
              -> UserMapper 代理（MyBatis）
                 -> HikariCP -> H2
        -> 事务提交/回滚
     -> 全局异常处理器（有异常时）
  -> 响应 JSON
```

**事务失效 5 场景**（`UserServiceImpl` 类尾有详细版）：

| # | 场景 | 为什么失效 | 怎么修 |
| --- | --- | --- | --- |
| 1 | 同类内部 `this.xxx()` 调用 | 走的是原始对象，绕过了代理 | 拆到另一个 Bean / 注入自己 / `AopContext.currentProxy()` |
| 2 | 方法不是 `public` | 代理只拦 public 方法 | 改成 public |
| 3 | 异常被 `try-catch` 吃掉 | 代理看不到异常，照常提交 | 重新抛出 / `setRollbackOnly()` |
| 4 | 抛受检异常 | 默认只回滚 `RuntimeException` | `@Transactional(rollbackFor = Exception.class)` |
| 5 | 类没被 Spring 管理 / 引擎不支持事务 | 没有代理 / MyISAM 无事务 | 加 `@Service`、换 InnoDB |

**这些坑的共同根因：注解只对「代理对象」生效。**

### 4. 自动配置到底自动了什么

```
@SpringBootApplication
  -> @EnableAutoConfiguration
     -> 读 classpath 上所有 jar 里的
        META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
     -> 得到几百个候选配置类
     -> 逐个判断条件注解：
          @ConditionalOnClass(DataSource.class)        classpath 有才生效
          @ConditionalOnMissingBean(DataSource.class)  用户自己定义了就让位
          @ConditionalOnProperty(prefix="spring.h2.console", name="enabled")
     -> 生效的配置类注册 Bean
```

本工程实际被触发的自动配置：

| 触发条件 | 生效的自动配置 | 产生的 Bean |
| --- | --- | --- |
| classpath 有 `spring-webmvc` | `WebMvcAutoConfiguration` | `DispatcherServlet`、`RequestMappingHandlerMapping`、`HttpMessageConverter` |
| classpath 有 H2 驱动 + 配了 `spring.datasource.url` | `DataSourceAutoConfiguration` + `HikariCP` | `DataSource` 连接池 |
| classpath 有 `mybatis-spring-boot-starter` | `MybatisAutoConfiguration` | `SqlSessionFactory`、`SqlSessionTemplate` |
| 配了 `spring.sql.init.*` | `SqlInitializationAutoConfiguration` | 启动时执行 `schema.sql` / `data.sql` |
| classpath 有 `jackson-databind` | `JacksonAutoConfiguration` | 全局 `ObjectMapper` |
| 配了 `spring.h2.console.enabled=true` | `H2ConsoleAutoConfiguration` | `/h2-console` 那个独立 Servlet |
| classpath 有 `aspectjweaver` | `AopAutoConfiguration` | `AnnotationAwareAspectJAutoProxyCreator` |
| 有 `@EnableAsync` / `@EnableScheduling` | `TaskExecutionAutoConfiguration` | `TaskExecutor` / `TaskScheduler` |

**定制方式（优先级从低到高）：** 改 yml 属性 < 写 `WebMvcConfigurer` 之类的扩展点 < 自己定义同类型 Bean（`@ConditionalOnMissingBean` 会让位）。

### 5. 分层职责速记

| 层 | 职责 | 不该做什么 | 前端对照 |
| --- | --- | --- | --- |
| `controller` | 接参、校验、调 service、包 `Result` | 写业务规则、直接操作 Mapper | 路由处理函数（薄） |
| `service` | 业务规则、事务边界、发事件 | 出现 `HttpServletRequest` | service / useCase 层 |
| `mapper` | 一条 SQL 一件事 | 拼业务判断 | DAO / repository |
| `dto` | 定义对外契约 | 携带业务逻辑 | 请求/响应 TS 类型 |
| `common` | 跨层复用的横切设施 | 依赖任何具体业务类 | utils + 全局错误处理 |

## 动手任务

完整清单（含目标、改哪里、验收命令）见 [`practice/SpringBootPractice.md`](src/main/java/com/javastudy/stage08/practice/SpringBootPractice.md)：

1. 给用户列表加分页排序参数（重点：排序字段必须白名单，不能直接 `${}` 拼接）。
2. 新增「按年龄区间查询」（重点：动态 SQL 与 count/select 条件必须一致）。
3. 让 `@LogExecution` 只记录慢请求（重点：自定义注解加属性）。
4. 故意制造一次事务回滚（重点：验证 `rollbackFor` 与"没有事务"的区别）。
5. 把 H2 换成 MySQL（重点：迁移检查清单）。
6. 用 `@TransactionalEventListener` 改造成事务提交后发邮件（重点：脏数据是怎么产生的）。
7. 加分项：traceId、`ResponseBodyAdvice` 统一包装、`@within` 切入点、自定义调度线程池。

## 自测题

<details>
<summary>1. `@SpringBootApplication` 是哪三个注解的组合？各自解决什么问题？</summary>

`@SpringBootConfiguration`（= `@Configuration`，声明配置类，让 Boot 能找到主类）、
`@EnableAutoConfiguration`（按 classpath 与条件注解加载自动配置类）、
`@ComponentScan`（从当前包递归扫描 `@Component` 等注解）。
启动类必须放在最外层包，否则后两个注解扫不到子包里的 Bean。
</details>

<details>
<summary>2. IoC 和 DI 是什么关系？为什么推荐构造器注入？</summary>

IoC 是思想（对象创建权交给容器），DI 是实现手段（容器把依赖注入进来）。
构造器注入的三个好处：字段可以是 `final`（不可变、线程安全）；不用 Spring 也能 new 出来单元测试；
依赖写在构造器签名上，依赖过多时一眼能看出这个类职责太重。
</details>

<details>
<summary>3. `@RestController` 与 `@Controller` 有什么区别？</summary>

`@RestController` = `@Controller` + `@ResponseBody`。
`@Controller` 的方法返回值默认被当作视图名（去找模板渲染 HTML）；
加了 `@ResponseBody` 后返回值交给 `HttpMessageConverter`（Jackson）序列化成 JSON 写进响应体。
</details>

<details>
<summary>4. `@Valid` 和 `@Validated` 有什么区别？什么情况下 `@PathVariable @Min(1)` 会静默失效？</summary>

`@Valid` 是 Jakarta 标准注解，用在参数上触发对象内部的字段校验；
`@Validated` 是 Spring 的注解，除了同样的作用，还支持**分组**（`@Validated(Create.class)`），
并且标注在 `@Service`/`@Controller` **类上**时，会为该 Bean 创建校验代理，让方法参数级约束（如 `@PathVariable @Min(1)`）生效。
类上不写 `@Validated`，这类方法参数约束就会被静默忽略 —— 不报错，最坑。
</details>

<details>
<summary>5. 为什么业务异常要继承 `RuntimeException` 而不是 `Exception`？</summary>

两点：一是调用方不必到处 `throws`/`try-catch`，业务代码干净，异常交给全局处理器；
二是 Spring 的声明式事务**默认只对 `RuntimeException` 和 `Error` 回滚**，
定义成受检异常而 `rollbackFor` 又没配，异常抛出后事务照样提交，数据只改一半。
</details>

<details>
<summary>6. `#{}` 和 `${}` 的区别？什么时候只能用 `${}`？</summary>

`#{}` 编译成 JDBC 预编译占位符 `?`，由驱动做转义，能防 SQL 注入；
`${}` 是字符串直接拼接，有注入风险。
只有「表名、列名、排序方向」这类**结构性**参数不能用预编译占位符时才用 `${}`，
并且必须做服务端白名单校验（见动手任务 1）。
</details>

<details>
<summary>7. `@Transactional` 为什么会失效？至少说出 4 种场景。</summary>

① 同类内部 `this.method()` 调用，绕过代理；
② 方法不是 `public`，代理拦不到；
③ 异常被自己 `try-catch` 掉，代理看不到；
④ 抛的是受检异常而没配 `rollbackFor = Exception.class`；
⑤ 类没被 Spring 管理（自己 new 的），或数据库引擎不支持事务（如 MyISAM）。
共同根因：注解只在「通过代理调用」时生效。
</details>

<details>
<summary>8. `@EventListener` 和 `@TransactionalEventListener` 有什么区别？为什么发邮件要用后者？</summary>

`@EventListener` 在 `publishEvent` 被调用的那一刻**同步**执行，此时发布方的事务还没提交。
如果邮件发出去了、后续事务却回滚了，就会出现「用户没创建成功却收到欢迎邮件」的脏数据。
`@TransactionalEventListener(phase = AFTER_COMMIT)` 把监听器注册为事务同步器，**事务提交成功后**才执行；
事务回滚时默认不执行。注意此时已无事务，监听器里若要写库，需显式 `@Transactional(propagation = REQUIRES_NEW)`。
</details>

## 验收标准

**必须全部通过：**

- [ ] `mvn -q clean package` 编译打包成功，无编译错误、无警告性废弃 API（不使用 `@MockBean`）。
- [ ] `mvn spring-boot:run` 一次启动成功，控制台出现 `Tomcat started on port 8080` 与 `Started Stage08Application`。
- [ ] 启动日志中能看到 MyBatis 执行 `schema.sql` / `data.sql` 的痕迹，且 `GET /api/users` 返回 `total = 10`。
- [ ] `mvn test` 三个测试全部通过（分页、创建、参数校验失败）。
- [ ] `curl http://localhost:8080/api/hello` 返回 `code = 0`，`message` 里含 yml 配置的问候语。
- [ ] 不带 `X-Token` 访问 `/api/users` 返回 **401**；带正确 token 返回 **200**。
- [ ] `POST /api/users` 传非法参数返回 **400 + code=40001**，`message` 里能看到具体字段错误。
- [ ] `GET /api/users/999999` 返回 **404 + code=40401**。
- [ ] 创建用户后，控制台依次出现：MyBatis 的 insert SQL -> `[创建] 用户已创建` -> `[事件] 收到 UserCreatedEvent` -> `[异步] 已向 ... 发送欢迎邮件`（线程名不同）。
- [ ] 启动约 10 秒后出现 `[定时任务] 第 1 次心跳`，之后每 30 秒一次。
- [ ] 带 `@LogExecution` 的接口被调用时，控制台出现 `[AOP] ... 耗时=xxms`。
- [ ] H2 控制台 `jdbc:h2:mem:javastudy` / `sa` / 空密码能连上，`SELECT * FROM users` 能看到数据。

**能讲清楚（自查）：**

- [ ] 能画出「浏览器 -> Filter -> Interceptor -> Controller -> Service 代理 -> Mapper -> DB」这条链路。
- [ ] 能解释本工程里哪些 Bean 是被 AOP 代理过的（`UserServiceImpl`、`UserController`、`UserMapper`、`AsyncTaskService`），为什么。
- [ ] 能解释为什么把 H2 换成 MySQL 时，`data.sql` 可能报 `Duplicate entry`，以及两种修法。
