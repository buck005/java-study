# 阶段 7：Web 与 HTTP 基础（内嵌 Tomcat + Servlet）

> 面向前端工程师：用「Express / Koa 中间件 + fetch」的心智模型理解 Java Web。
> 本阶段手写一个不依赖 Spring 的 Web 服务：`java -cp ... com.javastudy.stage07.Main` 启动后监听 8080，用 curl 或浏览器即可验证。

## 学习目标

1. 能说清一次 HTTP 请求从「浏览器发出」到「Servlet 返回 JSON」中间经过了哪些环节（Connector → Filter → Servlet → 响应）。
2. 掌握 Servlet 生命周期（构造 → init → service → destroy）与「单例多线程」带来的线程安全问题。
3. 会用 `HttpServletRequest / HttpServletResponse` 读写请求参数、路径、请求体、状态码、响应头。
4. 理解 `Filter`（容器级、洋葱模型）与 `Listener`（应用级事件）各自的职责，并能说出 Filter 与 Spring 拦截器的区别。
5. 会设计 RESTful 接口与统一响应体（code / message / data），并正确处理 200 / 201 / 400 / 404 / 500。
6. 会用 Jackson 做 JSON 序列化，知道时间类型、Long 大整数、未知字段这些坑。
7. 理解 CORS 预检（OPTIONS）为什么会发生、`Access-Control-Allow-Origin: *` 为什么不能和 Cookie 一起用。
8. 亲手感受到「手写 Servlet 做 CRUD 有多繁琐」，为阶段 8 的 Spring MVC 打好动机。

## 文件导读

| 文件 | 作用 | 前端 / Node 对照 |
| --- | --- | --- |
| `pom.xml` | 只有两个能力：内嵌 Tomcat + Jackson | `package.json` 里只装 `express` + JSON 库 |
| `src/main/java/com/javastudy/stage07/Main.java` | 创建 Tomcat、绑 8080、注册所有组件、打印 curl 清单 | `const app = express(); app.use(...); app.listen(8080)` |
| `servlet/HelloServlet.java` | 生命周期演示，返回 HTML | 一个简单的 GET 路由处理函数 |
| `servlet/UserServlet.java` | `/api/users` 的 5 个 REST 端点（内存 Map 存储） | `router.get/post/put/delete` + 手写 `req.params` 解析 |
| `filter/LogFilter.java` | 请求日志、耗时、traceId | Koa 的 `async (ctx, next)` 日志中间件 |
| `filter/CorsFilter.java` | 处理 OPTIONS 预检、写 CORS 响应头 | `app.use(cors({ origin, credentials: true }))` |
| `listener/AppLifecycleListener.java` | 应用启动时造「假数据库」，停止时清理 | 启动时初始化全局数据 + `process.on('SIGTERM')` |
| `model/User.java` | 实体类，`@JsonFormat` 控制时间格式 | TS 的 `interface User` + 序列化规则 |
| `util/JsonUtil.java` | 全局单例 ObjectMapper，含 JavaTimeModule | 封装好的 `JSON.stringify/parse` |
| `util/Result.java` | 统一响应体 `{code, message, data}` | axios 响应拦截器统一解包的结构 |
| `practice/Stage07Practice.java` | 3 个任务 + 参考答案 + 可单独运行的自检 | 把业务逻辑抽出来写单测的思路 |
| `README.md` | 本文档（含 HTTP 速查与接口清单） | — |

## 运行方式

### 前置条件

- JDK 21+：`java -version`
- Maven 3.9+：`mvn -v`
- 8080 端口空闲：`lsof -nP -iTCP:8080 -sTCP:LISTEN`（有输出就先停掉占用进程）

### 方式一：Maven 打包后运行（推荐）

```bash
cd /Users/cloud/kingmac/web/java-study/stage-07-web

# 1) 编译打包（模块内构建，只依赖父 pom 的配置，不需要同级其它 stage 模块存在）
mvn -q clean package

# 2) 导出依赖 jar 列表到 target/cp.txt
mvn -q dependency:build-classpath -Dmdep.outputFile=target/cp.txt

# 3) 启动（macOS / Linux 用冒号分隔；Windows 把 : 换成 ;）
java -cp "target/classes:$(cat target/cp.txt)" com.javastudy.stage07.Main
```

如果你在工程根目录执行（所有 stage 模块都齐备时），等价命令是：

```bash
mvn -q -pl stage-07-web -am clean package
mvn -q -pl stage-07-web dependency:build-classpath -Dmdep.outputFile=target/cp.txt
java -cp "stage-07-web/target/classes:$(cat stage-07-web/target/cp.txt)" com.javastudy.stage07.Main
```

看到下面的输出就说明启动成功，可以另开一个终端执行 curl：

```
[AppLifecycleListener] contextInitialized ... 已初始化 3 条假数据
[LogFilter] init ...
[HelloServlet] init ...
 阶段 7 服务已启动：http://localhost:8080    （Ctrl+C 停止）
```

停止：`Ctrl+C`（Main 里注册了 shutdown hook，会打印完整的 destroy / contextDestroyed 日志）。

### 方式二：只验证练习代码（不启动服务、不占端口）

在 `stage-07-web` 目录下：

```bash
java -cp "target/classes:$(cat target/cp.txt)" com.javastudy.stage07.Main practice

# 等价写法：
java -cp "target/classes:$(cat target/cp.txt)" com.javastudy.stage07.practice.Stage07Practice
```

输出会演示分页容错、页码越界、参数校验与统一响应体长什么样，方便先看效果再写 TODO。

### 方式三：不用 Maven，只用 javac

需要先有 5 个 jar（Maven 第一次构建后就会下载到本地仓库）：

- `~/.m2/repository/org/apache/tomcat/embed/tomcat-embed-core/10.1.34/tomcat-embed-core-10.1.34.jar`
- `~/.m2/repository/com/fasterxml/jackson/core/jackson-databind/2.17.2/jackson-databind-2.17.2.jar`
- `~/.m2/repository/com/fasterxml/jackson/core/jackson-core/2.17.2/jackson-core-2.17.2.jar`
- `~/.m2/repository/com/fasterxml/jackson/core/jackson-annotations/2.17.2/jackson-annotations-2.17.2.jar`
- `~/.m2/repository/com/fasterxml/jackson/datatype/jackson-datatype-jsr310/2.17.2/jackson-datatype-jsr310-2.17.2.jar`

```bash
cd /Users/cloud/kingmac/web/java-study/stage-07-web
find src/main/java -name "*.java" > sources.txt

CP="$HOME/.m2/repository/org/apache/tomcat/embed/tomcat-embed-core/10.1.34/tomcat-embed-core-10.1.34.jar:\
$HOME/.m2/repository/com/fasterxml/jackson/core/jackson-databind/2.17.2/jackson-databind-2.17.2.jar:\
$HOME/.m2/repository/com/fasterxml/jackson/core/jackson-core/2.17.2/jackson-core-2.17.2.jar:\
$HOME/.m2/repository/com/fasterxml/jackson/core/jackson-annotations/2.17.2/jackson-annotations-2.17.2.jar:\
$HOME/.m2/repository/com/fasterxml/jackson/datatype/jackson-datatype-jsr310/2.17.2/jackson-datatype-jsr310-2.17.2.jar"

javac -encoding UTF-8 -cp "$CP" -d out @sources.txt
java -cp "out:$CP" com.javastudy.stage07.Main
```

### 关于 `java -jar`

本模块没有配置 fat jar 插件，所以 `java -jar stage-07-web-1.0.0.jar` 会因为没有 `Main-Class` 清单、也找不到依赖 jar 而失败。
想打成「一个 jar 直接跑」，在 `stage-07-web/pom.xml` 的 `<build><plugins>` 里加：

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-shade-plugin</artifactId>
    <version>3.5.1</version>
    <executions>
        <execution>
            <phase>package</phase>
            <goals><goal>shade</goal></goals>
            <configuration>
                <transformers>
                    <transformer implementation="org.apache.maven.plugins.shade.resource.ManifestResourceTransformer">
                        <mainClass>com.javastudy.stage07.Main</mainClass>
                    </transformer>
                </transformers>
            </configuration>
        </execution>
    </executions>
</plugin>
```

之后 `java -jar stage-07-web/target/stage-07-web-1.0.0.jar` 即可。
注意：Tomcat 的分层 jar（`tomcat-embed-core` 里的 `META-INF/services`）在 shade 时需要合并，教学用 `-cp` 更省心。

## 接口清单与 curl 示例

| 方法 | 路径 | 说明 | 成功状态码 | 失败状态码 |
| --- | --- | --- | --- | --- |
| GET | `/hello` | 生命周期演示，返回 HTML | 200 | — |
| GET | `/api/users` | 用户列表 | 200 | — |
| GET | `/api/users/{id}` | 查单个用户 | 200 | 400（id 非数字）、404（不存在） |
| POST | `/api/users` | 新建用户，JSON 请求体 | 201 | 400（JSON 非法 / 校验失败） |
| PUT | `/api/users/{id}` | 更新用户，只改传了的字段 | 200 | 400、404 |
| DELETE | `/api/users/{id}` | 删除用户 | 200 | 400、404 |
| OPTIONS | `/api/users` | CORS 预检，由 CorsFilter 直接返回 | 204 | — |

所有接口返回统一结构：

```json
{ "code": 0, "message": "ok", "data": {} }
```

`code = 0` 表示成功；失败时 `code` 与 HTTP 状态码一致（400 / 404 / 500），`message` 是可直接展示给用户的文案。

### 1. 生命周期演示

```bash
curl -i http://localhost:8080/hello
```

浏览器直接打开也行。多刷新几次，页面上的访问计数会一直增加——因为 Servlet 是单例，计数是共享状态。

### 2. 用户列表

```bash
curl -i http://localhost:8080/api/users
```

```json
{"code":0,"message":"ok","data":[{"id":1,"name":"张三","email":"zhangsan@example.com","age":28,"createdAt":"2026-12-26 10:30:00"}]}
```

### 3. 查单个用户

```bash
curl -i http://localhost:8080/api/users/1
```

### 4. 新建用户（POST + JSON 请求体）

```bash
curl -i -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"name":"赵六","email":"zhaoliu@example.com","age":26}'
```

预期：`HTTP/1.1 201`，`Location: /api/users/4`，响应体里带有服务端生成的 `id` 与 `createdAt`。

故意传错，观察 400：

```bash
curl -i -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"name":"  ","age":200}'
```

### 5. 更新用户（PUT）

```bash
curl -i -X PUT http://localhost:8080/api/users/2 \
  -H "Content-Type: application/json" \
  -d '{"name":"李四（已改名）","age":31}'
```

只传 `name` 与 `age`，`email`、`createdAt` 保持原值——这就是代码里「先合并再校验、通过才写回」的意义。

### 6. 删除用户（DELETE）

```bash
curl -i -X DELETE http://localhost:8080/api/users/3
```

### 7. 模拟浏览器 CORS 预检

```bash
curl -i -X OPTIONS http://localhost:8080/api/users \
  -H "Origin: http://localhost:5173" \
  -H "Access-Control-Request-Method: POST" \
  -H "Access-Control-Request-Headers: Content-Type"
```

预期：`HTTP/1.1 204`，响应头包含 `Access-Control-Allow-Origin: http://localhost:5173`、
`Access-Control-Allow-Methods`、`Access-Control-Allow-Headers`、`Access-Control-Max-Age`，
而且控制台里**没有** `LogFilter --> ...` 之后的业务日志（预检被 CorsFilter 拦截，没进业务代码）。

### 8. 观察错误响应

```bash
curl -i http://localhost:8080/api/users/999   # 404 + {"code":404,...}
curl -i http://localhost:8080/api/users/abc   # 400 + {"code":400,...}
curl -i http://localhost:8080/not-exists      # 容器返回的 404（默认错误页，不是 JSON）
```

最后一条特别值得注意：**没被 Servlet 处理的路径，返回的是 Tomcat 的 HTML 错误页**。
真实项目会用统一异常处理 + 自定义 ErrorPage 把它也变成 JSON，否则前端 `res.json()` 会直接抛错。

## HTTP 基础知识（前端视角速查）

### 方法语义：安全（safe）与幂等（idempotent）

| 方法 | 语义 | 安全 | 幂等 | 典型场景 |
| --- | --- | --- | --- | --- |
| GET | 查询 | 是 | 是 | 列表、详情（可被浏览器/CDN 缓存） |
| POST | 新建 / 提交 | 否 | 否 | 创建资源、登录、下单 |
| PUT | 整体替换（本项目用作局部更新） | 否 | 是 | 更新资料 |
| PATCH | 局部更新 | 否 | 否（取决于实现） | 改一个字段 |
| DELETE | 删除 | 否 | 是 | 删除资源 |
| OPTIONS | 询问能力 | 是 | 是 | CORS 预检、查 Allow 头 |

- **幂等** = 执行一次和执行 N 次，服务端状态相同。GET/PUT/DELETE 必须幂等，POST 不必。
- 为什么前端要关心幂等：网络超时后你是否敢重试，取决于接口是否幂等。支付类 POST 重试会导致重复扣款，必须加幂等键。
- GET 不要带副作用的操作（如 `GET /user/delete?id=1`），否则会被浏览器预取、爬虫、CDN 缓存坑死。

### 常见状态码

| 状态码 | 含义 | 前端该怎么处理 |
| --- | --- | --- |
| 200 OK | 成功 | 正常取 `data` |
| 201 Created | 已创建 | 一般配合 `Location` 头，创建后跳详情页 |
| 204 No Content | 成功但无响应体 | 不要再 `res.json()`，会解析失败 |
| 301 / 302 | 永久 / 临时重定向 | 浏览器自动跟随，前端通常无感 |
| 304 Not Modified | 协商缓存命中 | 用本地缓存 |
| 400 Bad Request | 请求参数/格式错误 | 展示 `message`，通常是表单校验问题 |
| 401 Unauthorized | 未认证（没登录 / token 过期） | 跳登录页 |
| 403 Forbidden | 已认证但无权限 | 提示「无权限」 |
| 404 Not Found | 资源不存在 / 路径写错 | 提示或跳 404 页 |
| 405 Method Not Allowed | 方法不支持（如对只读接口发 DELETE） | 检查前端请求方法 |
| 429 Too Many Requests | 被限流 | 退避重试 |
| 500 Internal Server Error | 服务端异常 | 提示「服务异常」，并上报 traceId |
| 502 / 504 | 网关错误 / 网关超时 | 重试或提示网络异常 |

关键区分：**4xx 是客户端的问题，5xx 是服务端的问题**。别用 200 包一个 `code: 500` 来糊弄——监控、告警、网关缓存全都依赖状态码。

### Header（前端最常打交道的几个）

| Header | 方向 | 用途 |
| --- | --- | --- |
| `Content-Type` | 双向 | 报文类型；`application/json;charset=UTF-8` 表示 JSON |
| `Accept` | 请求 | 客户端期望的响应类型 |
| `Authorization` | 请求 | 常见为 `Bearer <token>` |
| `Cookie` / `Set-Cookie` | 请求 / 响应 | 浏览器自动携带与写入，前端 JS 读不到 `HttpOnly` 的 |
| `Cache-Control` / `ETag` / `If-None-Match` | 双向 | 强缓存与协商缓存 |
| `Origin` / `Referer` | 请求 | 跨域判断来源、防盗链（`Origin` 不含路径，`Referer` 含） |
| `Access-Control-*` | 响应 | 跨域许可 |
| `X-Trace-Id` | 响应 | 本项目自定义，报错时把它贴给后端，能精确定位一次请求 |

### Cookie / Session / Token 的区别

| 方案 | 状态存在哪 | 怎么带 | 优点 | 缺点 |
| --- | --- | --- | --- | --- |
| Cookie | 浏览器（4KB，可被 JS 读，除非 `HttpOnly`） | 浏览器自动带 | 简单 | 用户可改、跨域受限、移动端不友好 |
| Session | 服务端内存/Redis，浏览器只存 sessionId | 浏览器自动带 Cookie | 服务端可主动失效 | 多实例要共享存储（粘性会话/Redis）；有 CSRF 风险 |
| Token（JWT） | 客户端自己存（localStorage / memory） | 手动加 `Authorization` | 无状态、易跨域、适合多端 | 主动失效难（要黑名单）；泄露即被冒用；体积大 |

- 跨域带 Cookie 需要三件套：前端 `credentials: 'include'`（axios `withCredentials: true`）、
  服务端 `Access-Control-Allow-Credentials: true`、以及 `Allow-Origin` 必须是**具体域名**（不能是 `*`）。
- JWT 只是「签名的字符串」，本身不加密，别往 payload 里塞手机号、身份证。
- Session 与 Token 不是互斥的：Session 也能用 Token 作为 sessionId 存 Redis，各有取舍。

### CORS 预检（Preflight）

1. 浏览器发现这是跨域请求，且满足以下任一条件 → 先发 `OPTIONS` 预检：
   方法不是 GET/POST/HEAD；`Content-Type` 不是 `application/x-www-form-urlencoded`、`multipart/form-data`、`text/plain`；带了自定义请求头。
2. 预检请求带 `Origin`、`Access-Control-Request-Method`、`Access-Control-Request-Headers`，**不带 Cookie、不带业务数据**。
3. 服务端回 2xx（本项目 204）+ `Access-Control-Allow-*` 头。
4. 浏览器校验通过后，才发真正的请求；任何一个头缺失都会在控制台报 CORS 错误，而网络面板里真实请求根本不出现。
5. `Access-Control-Max-Age` 可以缓存预检结果，减少 OPTIONS 次数。

本项目的 `CorsFilter` 就是第 3 步的实现；注意它必须在鉴权之前执行，否则 OPTIONS 会被 401 拦掉。

### RESTful 命名规范

- 用**名词复数**表示资源：`/api/users`、`/api/orders`，不要 `/api/getUserList`。
- 用 **HTTP 方法**表达动作：查 = GET，增 = POST，改 = PUT/PATCH，删 = DELETE，不要把动词塞进 URL。
- **层级**表示从属关系：`/api/users/1/orders`（用户 1 的订单），层级一般不超过 2 层。
- **路径参数**标识资源（`/users/{id}`），**查询参数**做过滤/分页/排序（`?page=1&size=10&sort=-createdAt`）。
- **版本**放在路径最前或 Header：`/api/v1/users`。
- **统一响应结构 + 错误码**：`{code, message, data}`；错误码要能唯一定位一类问题。
- 状态码要语义化：创建成功 201、删除成功 200/204、参数错 400、不存在 404、无权限 403。

## 动手任务

> 练习都在 `practice/Stage07Practice.java`。先看 TODO 注释自己写，写完运行方式二的自检命令，最后再对照「参考答案」。

### 任务 0（热身）：把整条链路跑一遍

1. 启动服务，用 curl 依次调用 README 里的 8 个示例接口。
2. 对照控制台日志，找出：Listener 的 `contextInitialized`、Servlet 的 `init`、每次请求的 `LogFilter -->` / `<--`、`service` 日志。
3. 回答：为什么 `GET /api/users/abc` 返回 400，而 `GET /not-exists` 返回的是 HTML？

### 任务 1：给 `/api/users` 加分页参数 `page` / `size`

实现 `Stage07Practice.page(...)`：

- `page` 从 1 开始，小于 1 按 1 处理；`size` 小于等于 0 用默认 10，大于 100 截断为 100。
- 返回 `{list, page, size, total, totalPages}`，`totalPages` 向上取整。
- 页码越界返回空列表，不抛异常。

进阶：改造 `UserServlet.doGet`，让它读取 `req.getParameter("page")` / `req.getParameter("size")`，
注意 `getParameter` 返回的是 `String`（可能是 null），需要自己解析并容错。

### 任务 2：给 POST 加参数校验（`name` 非空、`age` 1~150）

实现 `Stage07Practice.validate(...)`：

- 收集**所有**错误而不是遇到第一个就返回。
- `name` 空白（`"   "`）也算空；长度不超过 20。
- `age` 不能为 null，范围 1~150。
- `email` 非空且包含 `@`。
- 全部通过返回空列表（不是 null）。

进阶：把 `UserServlet.checkBasics` 换成调用你自己的 `validate`，把错误列表用 `；` 拼接后放进 `Result.message`。

### 任务 3：把统一响应抽成工具方法

实现 `Stage07Practice.writeJson(...)`，并把 `UserServlet.writeJson` 替换成调用它（或另建 `util/WebUtil`）。
要求：先 `setStatus`，再 `setContentType("application/json;charset=UTF-8")`，最后用 `JsonUtil.toJson` 序列化并写出。

做完后对比一下：抽取前后 `UserServlet` 少了多少行？如果再加 10 个接口，还愿意手写这些模板代码吗？
——这就是 Spring MVC 要解决的问题。

### 附加挑战（不强制）

- 给 `LogFilter` 加上「只打印慢请求（> 100ms）」的开关，体会 Filter 的 init-param。
- 给 `UserServlet` 加 `doOptions`，手写一次 `Allow` 响应头，看看与 CorsFilter 的 204 是否冲突。
- 把 `AppLifecycleListener` 的假数据改成从 `application.properties` 读取，体会「初始化只做一次」的价值。

## 自测题

<details>
<summary>1. 一次请求到达 Servlet 之前会经过哪些环节？Filter 在其中的位置是什么？</summary>

委托给 Tomcat 后，Connector 接收 TCP 连接并解析 HTTP 报文 → 生成 `Request/Response` 对象 →
映射到对应 Context（Web 应用）→ 按 URL 匹配 Filter 链（洋葱模型，`chain.doFilter` 前是请求阶段，后是响应阶段）
→ 最后进入匹配到的 Servlet（`service` → `doGet`/`doPost`）。
Filter 位于「容器与 Servlet 之间」，比 Servlet 先执行，也比 Spring 拦截器更外层（拦截器在 DispatcherServlet 内部）。

</details>

<details>
<summary>2. Servlet 是单例的，为什么成员变量容易出事故？怎么避免？</summary>

容器只创建一个 Servlet 实例，所有请求由线程池中的不同线程并发调用它。
如果成员变量存「请求级数据」（当前用户、当前请求参数），A 请求写入后 B 请求会读到，出现串数据。
正确做法：请求数据放方法局部变量（栈上，线程私有）或 `ThreadLocal`；共享状态必须用线程安全类型（AtomicInteger、ConcurrentHashMap）并考虑复合操作加锁。

</details>

<details>
<summary>3. Filter 与 Spring 拦截器（HandlerInterceptor）有什么区别？</summary>

- Filter 属于 Servlet 规范，由容器调用，能拿到原始 `ServletRequest/Response`，可以改编码、包装请求、处理静态资源与所有 URL。
- 拦截器属于 Spring MVC，由 DispatcherServlet 调用，能拿到 `HandlerMethod`（知道将要执行哪个 Controller 方法），适合做登录校验、权限、日志埋点。
- 执行顺序：Filter → DispatcherServlet → Interceptor.preHandle → Controller → Interceptor.postHandle → 视图/响应 → Filter 后置。
- Filter 无法直接使用 Spring 的依赖注入能力（除非通过 `DelegatingFilterProxy` 桥接）。

</details>

<details>
<summary>4. 浏览器为什么会先发 OPTIONS？服务端少写一个头会怎样？</summary>

跨域且属于「非简单请求」（PUT/DELETE、`Content-Type: application/json`、自定义头）时，浏览器必须先预检，
确认服务端允许该方法与请求头，才会发真正的请求——这是为了防止跨域请求对服务端产生「未预期的副作用」。
少了 `Access-Control-Allow-Origin`、`Allow-Methods`、`Allow-Headers` 中任何一个，预检就失败，
浏览器在控制台报 CORS 错误，真实请求不会发出（网络面板里看不到）。
另外预检不带 Cookie，所以鉴权逻辑不能拦 OPTIONS。

</details>

<details>
<summary>5. 为什么 `Access-Control-Allow-Origin: *` 不能和 Cookie 一起用？</summary>

规范规定：当 `Access-Control-Allow-Credentials: true` 时，`Access-Control-Allow-Origin` 不能是通配符 `*`，必须是具体来源。
否则任意网站都能带着用户 Cookie 读取响应，等于绕过同源策略。
正确做法：服务端校验请求的 `Origin` 是否在白名单里，通过则把该 `Origin` 原样回显，并加 `Vary: Origin`（避免代理缓存串味）。

</details>

<details>
<summary>6. Cookie、Session、JWT 各适合什么场景？</summary>

- Cookie 是存储载体，不是认证方案。
- 单体应用 + 同域 + 需要「服务端可强制下线」→ Session（放 Redis 以支持多实例）。
- 前后端分离、多端（Web/App/小程序）、跨域、服务间调用 → JWT（无状态，但要注意过期、刷新与黑名单）。
- 安全要点：Session 要防 CSRF（SameSite + CSRF Token）；JWT 要防 XSS 窃取（别放 localStorage 更好的是 HttpOnly Cookie），payload 不要放敏感信息。

</details>

<details>
<summary>7. Jackson 序列化 `LocalDateTime` 会踩哪些坑？前端最容易遇到什么问题？</summary>

- 不注册 `JavaTimeModule`：直接抛 `InvalidDefinitionException`。
- 注册了但没关 `WRITE_DATES_AS_TIMESTAMPS`：输出 `[2026,12,29,10,30,0]` 数组，前端 `new Date()` 解析不了。
- 时区：`LocalDateTime` 没有时区信息，跨时区部署会有偏差；需要绝对时间时用 `Instant`/`OffsetDateTime` 并统一 UTC。
- Long 大整数：JS 只有 53 位精度，雪花 ID 会丢精度，要序列化成字符串。
- 前端多传字段：默认 `FAIL_ON_UNKNOWN_PROPERTIES` 会 400，本项目已关闭。

</details>

<details>
<summary>8. 手写 Servlet 做 CRUD 有哪些重复劳动？Spring MVC 分别用什么解决？</summary>

重复劳动与本项目的对应解法：

| 手写 Servlet 的痛点 | Spring MVC 的解法 |
| --- | --- |
| 每个 URL 都要 `addServletMappingDecoded` | `@RequestMapping` / `@GetMapping` |
| 手工从 pathInfo 解析 id、手工 `getParameter` 转型 | `@PathVariable` / `@RequestParam` + 类型转换器 |
| 手工 `readBody` + `JsonUtil.fromJson` | `@RequestBody` |
| 手工校验 + 拼错误信息 | `@Valid` + `@NotBlank/@Min/@Max` + `MethodArgumentNotValidException` |
| 每个方法重复 `setStatus/setContentType/write` | `@RestController` + 返回值自动序列化 |
| 异常穿透成 HTML 500 页 | `@RestControllerAdvice` 全局异常处理 |
| 每个 Servlet 自己管依赖 | IoC 容器统一注入（`@Service`/`@Repository`） |

</details>

## 验收标准

- [ ] 能独立启动服务，并用 curl 完整跑通 8 个示例（含 POST/PUT/DELETE 与 OPTIONS 预检）。
- [ ] 能对着控制台日志说出 Listener → Filter → Servlet 的执行顺序与次数（init 一次、service 每请求一次）。
- [ ] 能解释「为什么成员变量不能存请求级数据」，并说出至少两种线程安全的替代方案。
- [ ] 能说出 200/201/204/400/401/403/404/500 的适用场景，且本项目的接口状态码使用正确。
- [ ] 能解释 CORS 预检的触发条件，以及 `Allow-Origin: *` 与 `Allow-Credentials: true` 的冲突。
- [ ] 三个练习任务全部完成，`java -cp ... Main practice` 输出符合预期（分页容错、越界空列表、校验收集全部错误）。
- [ ] 能列出至少 5 条「手写 Servlet 的痛点」，并对应说出 Spring MVC 的解决方式（这是进入阶段 8 的门票）。
