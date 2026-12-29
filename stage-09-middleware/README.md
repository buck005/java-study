# 阶段 9：中间件与工程化（Redis + JWT + 限流 + 分布式锁）

> 面向前端工程师：把「登录鉴权」「缓存」「防刷」「并发扣库存」这四件后端必备的事，用最小可运行工程跑一遍。
> 心智模型对照：JWT ≈ 前端 localStorage 里的 token + axios 拦截器；服务端过滤器 ≈ axios 请求拦截器；
> Redis ≈ 一个跨进程共享的 `Map` 且有自动过期；限流 ≈ 接口防刷。

## 学习目标

1. 能说清一条受保护请求的完整链路：`Authorization: Bearer` → JwtAuthenticationFilter → SecurityContext → 授权规则 → Controller。
2. 会用 Spring Security 6（lambda DSL）配出**无状态**安全链，并解释为什么关 CSRF、为什么不用 Session。
3. 会用 jjwt 0.12.x 新 API 签发/解析 JWT，知道 payload 只是编码不是加密、密钥必须 ≥ 32 字节。
4. 能区分「认证失败（401）」和「授权失败（403）」，并用 RBAC（角色）控制接口访问。
5. 掌握 Cache-Aside 缓存模式，能说清缓存穿透 / 击穿 / 雪崩的成因与对应手段。
6. 会用 `SET NX PX` + Lua 写一个分布式锁，并解释「为什么 value 要唯一」「为什么解锁必须原子」。
7. 会用 Redis 做固定窗口限流，理解为什么限流状态必须共享、Redis 挂掉时如何取舍。
8. 具备「中间件不可用也要能跑」的工程意识：降级分支 + 友好提示 + 引导日志，而不是把 500 堆栈甩给前端。

## 文件导读

| 文件 | 作用 | 前端 / Node 对照 |
| --- | --- | --- |
| `pom.xml` | parent 直接指向 `spring-boot-starter-parent:3.5.0`，聚合 web/security/redis/validation + jjwt | `package.json` 里装 express、jsonwebtoken、ioredis |
| `docker-compose.yml` | 一条命令起 `redis:7-alpine` | 本地起一个依赖服务 |
| `src/main/resources/application.yml` | 端口、Redis 连接（**超时 1s**）、JWT 密钥与有效期、限流阈值 | `.env` / `config.json` |
| `Stage09Application.java` | 启动类 + 接口清单打印 | `app.listen(8080)` |
| `config/SecurityConfig.java` | 安全总闸门：放行名单、无状态、401/403 JSON、JWT 过滤器插入位置 | 全局中间件 + 路由鉴权 |
| `config/WebConfig.java` | 注册限流拦截器到 `/api/**` | `app.use('/api', rateLimit)` |
| `auth/JwtUtil.java` | 签发 / 解析 / 校验 token（jjwt 0.12.6 新 API） | `jwt.sign()` / `jwt.verify()` |
| `auth/JwtAuthenticationFilter.java` | 每个请求把 token 还原成登录身份 | axios 请求拦截器（但在服务端） |
| `auth/LoginRequest.java` | 登录入参 + `@NotBlank` | 表单校验 rules |
| `dto/TokenResponse.java` | 登录响应：token / username / role / expiresIn | 登录接口的返回类型 |
| `dto/UserInfo.java` | 缓存里存的用户信息（不含密码哈希） | 只暴露安全字段的 DTO |
| `model/User.java` / `model/Role.java` | 用户实体 / 角色枚举 | TS 的 `interface User`、联合类型 |
| `repository/InMemoryUserRepository.java` | 内存用户表，密码 BCrypt 加密存储 | 假数据层替代数据库 |
| `cache/UserCacheService.java` | 旁路缓存 + 空值防穿透 + Redis 不可用降级 | 手写缓存中间件 |
| `lock/RedisLockService.java` | 分布式锁：`SET NX PX` + Lua compare-and-delete | 跨进程互斥 |
| `ratelimit/RateLimitInterceptor.java` | 固定窗口限流（Redis INCR），本地降级 | 防刷中间件 |
| `service/StockService.java` | 库存扣减（临界区） | 业务 service |
| `controller/AuthController.java` | `POST /api/auth/login`、`GET /api/auth/me` | 登录路由 |
| `controller/ProfileController.java` | `/api/profile`、`/api/admin/dashboard`（`@PreAuthorize`） | 权限路由 |
| `controller/CacheDemoController.java` | 读缓存 / 删缓存 | 缓存演示接口 |
| `controller/LockDemoController.java` | 并发扣库存演示 | 并发演示接口 |
| `common/Result.java` / `BizException.java` / `GlobalExceptionHandler.java` | 统一响应、业务异常、全局异常（含 Redis 挂了与 403） | axios 响应拦截器 + 全局错误处理 |
| `practice/MiddlewarePractice.md` | 5 个动手任务（验证码、令牌桶、防雪崩、Redisson、事务后删缓存） | 练习清单 |
| `src/test/java/.../AuthFlowTest.java` | MockMvc 验证 401 与登录拿 token（**不需要 Redis**） | 接口测试 |

> 说明：`practice/MiddlewarePractice.md` 位于 `src/main/java/com/javastudy/stage09/practice/` 下（不参与编译，只作阅读材料）。

## 环境准备

### 前置条件

- JDK 21+：`java -version`
- Maven 3.9+：`mvn -v`
- Docker（可选，用于起 Redis）

### 方式一（推荐）：Docker 起 Redis

在 `stage-09-middleware` 目录下：

```bash
cd /Users/cloud/kingmac/web/java-study/stage-09-middleware

# 后台启动
docker compose up -d

# 看状态（STATUS 应该是 Up ... (healthy)）
docker compose ps

# 验证：应输出 PONG
docker compose exec redis redis-cli ping

# 停止（数据卷保留；加 -v 可连数据一起删）
docker compose down
```

不想用 compose 时，一条 `docker run` 等价：

```bash
docker run -d --name stage09-redis -p 6379:6379 redis:7-alpine
```

### 方式二：本机安装 Redis

```bash
brew install redis
brew services start redis
redis-cli ping     # PONG
```

### 方式三：什么中间件都不装（完全可以）

本项目**专门为这种情况做了降级**，你不装 Redis 也能把服务跑起来并完成认证部分的全部练习：

| 场景 | 不装 Redis 时的行为 |
| --- | --- |
| 启动 | 正常启动。Redis 是「第一次用到才连」，不是启动就连 |
| 登录 / 鉴权 / RBAC | 完全正常，不依赖 Redis |
| `GET /api/cache/users/{name}` | 返回 200，`source=db-fallback`，控制台打印「怎么启动 Redis」的引导 |
| `DELETE /api/cache/users/{name}` | 返回 200，提示「缓存没删掉，但 60 秒 TTL 后会自动回源」 |
| `POST /api/lock/stock/decrement` | 返回 **503** + 引导文案（拿不到锁就不进临界区，宁可失败也不能超卖） |
| 限流 | 自动降级为本地内存计数，仍能正常工作（多实例时精度下降） |
| 测试 `mvn test` | 全部通过（用例只走认证链路，且把 Redis 超时压到了 100ms） |

关键配置是 `application.yml` 里的 `spring.data.redis.timeout: 1s` / `connect-timeout: 1s`：
把连接超时压短，没装 Redis 时请求最多等 1 秒就抛异常并走降级，不会一直卡住页面。

## 启动与验证

### 1. 启动

```bash
cd /Users/cloud/kingmac/web/java-study/stage-09-middleware

# 方式一：直接跑（开发时最常用）
mvn spring-boot:run

# 方式二：打成可执行 jar 再跑
mvn clean package
java -jar target/stage-09-middleware-1.0.0.jar
```

看到这段就说明起来了（具体端口以日志为准）：

```
JWT 密钥初始化完成，token 有效期 3600 秒
Tomcat started on port 8080
 阶段 9 已启动：http://localhost:8080
```

跑测试（不需要 Redis、不需要占 8080 端口）：

```bash
mvn test
```

### 2. 登录拿 token

```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"123456"}'
```

期望输出（token 很长，已截断）：

```json
{"code":0,"message":"ok","data":{"token":"eyJhbGciOiJIUzI1NiJ9...","username":"admin","role":"ADMIN","expiresIn":3600}}
```

把 token 存进变量，后面都用它（macOS 自带 python3；装了 jq 也可以换成 `jq -r '.data.token'`）：

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"123456"}' \
  | python3 -c 'import sys,json;print(json.load(sys.stdin)["data"]["token"])')

echo "${TOKEN:0:30}..."
```

用 `user/123456` 再拿一个低权限 token，用于后面的 403 演示：

```bash
USER_TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"user","password":"123456"}' \
  | python3 -c 'import sys,json;print(json.load(sys.stdin)["data"]["token"])')
```

### 3. 带 token 访问受保护接口

```bash
# 当前登录人（token 里有什么）
curl -s http://localhost:8080/api/auth/me -H "Authorization: Bearer $TOKEN"

# 登录即可访问
curl -s http://localhost:8080/api/profile -H "Authorization: Bearer $TOKEN"

# 只有 ADMIN 能访问
curl -s -i http://localhost:8080/api/admin/dashboard -H "Authorization: Bearer $TOKEN"      # 200
curl -s -i http://localhost:8080/api/admin/dashboard -H "Authorization: Bearer $USER_TOKEN" # 403
```

反例，确认 401 而不是 500：

```bash
curl -s -i http://localhost:8080/api/profile                                       # 401，没带 token
curl -s -i http://localhost:8080/api/profile -H "Authorization: Bearer abc.def.ghi" # 401，token 伪造
```

### 4. 缓存接口验证

```bash
# 第一次：source=db（回源内存库，并写回缓存）
curl -s http://localhost:8080/api/cache/users/admin -H "Authorization: Bearer $TOKEN"

# 第二次：source=redis（缓存命中）
curl -s http://localhost:8080/api/cache/users/admin -H "Authorization: Bearer $TOKEN"

# 看 Redis 里的值（TTL 应该在 0~60 之间递减）
docker compose exec redis redis-cli get cache:user:admin
docker compose exec redis redis-cli ttl cache:user:admin

# 删缓存，再查一次会变回 source=db
curl -s -X DELETE http://localhost:8080/api/cache/users/admin -H "Authorization: Bearer $TOKEN"
curl -s http://localhost:8080/api/cache/users/admin -H "Authorization: Bearer $TOKEN"

# 缓存穿透演示：查不存在的用户，空值会被缓存 30 秒
curl -s http://localhost:8080/api/cache/users/nobody -H "Authorization: Bearer $TOKEN"   # 404
docker compose exec redis redis-cli get cache:user:nobody                                  # "__NULL__"
```

### 5. 分布式锁验证（并发扣库存）

初始库存 10，并发打 20 个请求，期望：**恰好 10 个 200，10 个 400（库存不足）**，库存不会变成负数。

```bash
for i in $(seq 1 20); do
  curl -s -o /dev/null -w "%{http_code}\n" -X POST \
    http://localhost:8080/api/lock/stock/decrement \
    -H "Authorization: Bearer $TOKEN" &
done; wait

# 看剩余库存（应该是 0）
curl -s http://localhost:8080/api/lock/stock -H "Authorization: Bearer $TOKEN"
```

输出里会看到 10 行 `200` 和 10 行 `400`（顺序随机）。想再试一次需要重启应用（库存是内存状态）。

没启动 Redis 时这一步会返回 503：

```json
{"code":503,"message":"Redis 不可用，分布式锁拿不到，为避免超卖本次操作已拒绝。请先启动 Redis：docker compose up -d"}
```

### 6. 限流验证

阈值是「同一身份 + 同一 URI，10 秒内 50 次」（`app.rate-limit.limit` / `window-seconds` 可改）。
快速打 60 次，前 50 次 200，之后 429：

```bash
for i in $(seq 1 60); do
  curl -s -o /dev/null -w "%{http_code} " \
    http://localhost:8080/api/profile -H "Authorization: Bearer $TOKEN"
done; echo
```

期望结尾出现一串 `429`，并且响应体是：

```json
{"code":429,"message":"请求过于频繁：同一身份在 10 秒内访问 /api/profile 超过 50 次，请 10 秒后再试"}
```

看 Redis 里的计数（过期后自动消失）：

```bash
docker compose exec redis redis-cli keys 'rl:*'
docker compose exec redis redis-cli get 'rl:/api/profile:admin'
```

> 提示：正常跟着本文档调试时，如果突然出现 429，等 10 秒或把 `app.rate-limit.limit` 调大即可。

## 核心概念讲解

### 一、Redis 五种基本数据类型与典型场景

Redis 的 key 都是字符串，区别在 **value 的结构**。选错类型会导致「一条命令能做的事，你写了十行代码」。

| 类型 | 结构 | 典型场景 | 常用命令 |
| --- | --- | --- | --- |
| String | 单个值（可以是 JSON、数字、二进制） | 缓存对象 JSON、计数器、分布式锁、验证码 | `SET` / `SETEX` / `SET NX PX` / `INCR` / `GET` |
| Hash | 一个 key 下多组 field-value | 存对象的多个字段（改一个字段不用整体覆盖）、购物车 | `HSET` / `HGET` / `HGETALL` / `HINCRBY` |
| List | 有序、可重复、两端进出 | 简单消息队列、最新 N 条动态、评论列表 | `LPUSH` / `RPOP` / `LRANGE` / `BRPOP` |
| Set | 无序、去重 | 点赞用户集合、抽奖、共同好友（交集） | `SADD` / `SISMEMBER` / `SINTER` / `SCARD` |
| ZSet（Sorted Set） | 去重 + 每个成员带 score，按 score 排序 | 排行榜、延时队列、滑动窗口限流 | `ZADD` / `ZREVRANGE` / `ZINCRBY` / `ZREMRANGEBYSCORE` |

本工程用到的：

- **String**：`cache:user:admin`（缓存 JSON）、`rl:/api/profile:admin`（计数）、`lock:stock`（锁）。
- **ZSet**（练习里会用到）：把每次请求的时间戳作为 score，用 `ZCOUNT` 数窗口内请求数，就是滑动窗口限流。

补充两个和类型无关但必须知道的点：

- **TTL**：`EXPIRE` / `SETEX`。缓存不设过期时间 = 数据永远不更新 + 内存迟早被写满。
- **key 命名**：`业务:对象:id`，必须有业务前缀。Redis 是共享的，`user:1` 这种名字迟早撞车。

### 二、缓存穿透 / 击穿 / 雪崩

三个词都表现为「数据库突然被打爆」，但成因和药方完全不同。

| 问题 | 一句话描述 | 触发条件 | 常用手段 |
| --- | --- | --- | --- |
| 缓存穿透 | 查一个**根本不存在**的数据，缓存永远不命中，每次都打到数据库 | 恶意用不存在的 id 刷接口 | 缓存空值（本工程 `__NULL__`）、布隆过滤器、参数合法性校验 |
| 缓存击穿 | 某个**热点 key 突然过期**，瞬间大量请求同时回源 | 秒杀商品、首页配置到期 | 互斥锁/单飞（只放一个请求回源）、逻辑过期不真删、热点 key 永不过期 |
| 缓存雪崩 | **大批 key 在同一时刻集体过期**，或 Redis 整个挂掉 | 批量预热时设了相同 TTL | TTL 加随机抖动、多级缓存、Redis 高可用（哨兵/集群）、限流降级兜底 |

本工程里的对应代码（`cache/UserCacheService`）：

- 穿透：查不到时把 `__NULL__` 写进缓存，TTL 30 秒（比正常值短，避免「刚注册的用户一直查不到」）。
- 雪崩：目前 TTL 固定 60 秒，**故意留成待改进状态** —— 练习任务 3 就是给它加随机抖动。
- 击穿：本项目没有热点 key 场景，注释里点出「要用互斥锁或逻辑过期」。

还有两个工程原则：

1. **数据库是权威数据源，缓存只是加速层**。缓存挂了要能回源，不能让接口跟着挂。
2. **更新策略**：先更新数据库，再**删除**缓存（而不是更新缓存）。删失败靠 TTL 兜底，极端场景靠延迟双删 / binlog 补偿。

### 三、分布式锁要点

单机用 `synchronized` / `ReentrantLock` 就够了；多实例部署时它们只锁得住自己那个 JVM，所以需要一把「大家都认」的锁。

Redis 实现的最小正确形态是三条命令：

```
加锁：SET lock:stock <随机uuid> NX PX 10000
解锁：Lua 脚本   if get(key) == uuid then del(key) end
续期：（手写版没有，Redisson 有看门狗）
```

四个必须理解的点：

1. **为什么用 `SET NX PX` 一条命令**：拆成「先 `SETNX` 再 `EXPIRE`」不是原子的，中间崩溃就是永久死锁。
2. **为什么 value 必须唯一**：锁过期后会被别人拿到，如果 value 都一样，你解锁时可能删掉别人的锁。
   用 UUID 当「持有者凭证」，解锁前先比对。
3. **为什么解锁必须 Lua**：`GET` 和 `DEL` 两条命令之间可能发生「锁过期 + 别人加锁」，于是你还是删错了对象。
   Lua 在 Redis 里单线程原子执行，这是唯一可靠的做法。
4. **TTL 怎么定**：必须大于临界区最长执行时间。定太短会「业务没跑完锁就没了」（另一个线程进来一起改数据）；
   定太长会「客户端崩溃后要等很久才能恢复」。Redisson 的看门狗（默认 30 秒、每 10 秒续一次）就是为这件事服务的。

手写锁做不到的事（所以生产建议 Redisson）：可重入、自动续期、等待唤醒（pub/sub，而不是 while + sleep 轮询）、
公平锁/读写锁、RedLock 多主。详见 `practice/MiddlewarePractice.md` 任务 4 的对比表。

限流和锁经常一起用：**锁保证「不超卖」，限流保证「系统不被压垮」**，两者解决的不是同一类问题。

### 四、JWT 无状态认证与 RBAC

**JWT 是什么**：三段 base64url —— `header.payload.signature`。

```
eyJhbGciOiJIUzI1NiJ9 . eyJzdWIiOiJhZG1pbiIsInJvbGUiOiJBRE1JTiIsImV4cCI6MTc2...} . 签名
```

- **payload 只是编码，不是加密**。任何人复制到 jwt.io 都能看到 `sub`、`role`、`exp`，所以不能放密码、手机号、身份证。
- **签名**保证「改一个字符就验不过」。把 `role` 从 USER 改成 ADMIN，签名校验必然失败 —— 这是它比「前端自己存一个 {role:'ADMIN'}」安全的地方。
- **服务端不存 token**（无状态）：验签 + 检查 `exp` 就够了，天然支持多实例、不需要会话共享。

**无状态的代价**（面试常问）：

| 问题 | 说明 | 常见解法 |
| --- | --- | --- |
| 无法主动踢人 | token 签发后到过期前一直有效 | 短有效期 + refreshToken、黑名单（存 Redis，key 用 jti）、把用户版本号放进 token |
| token 泄露即被冒用 | 谁拿到谁就是你 | HTTPS、别放 localStorage（更推荐 HttpOnly Cookie）、缩短有效期、绑定设备/IP |
| 体积比 sessionId 大 | 每个请求都带 | 少放自定义 claim，别塞整个用户对象 |

**本工程的认证链路**（一条请求从上到下）：

```
Authorization: Bearer <token>
        │
        ├─ JwtAuthenticationFilter         取出 token，验签 + 校验 exp，解析出 sub / role
        │                                  → UsernamePasswordAuthenticationToken(ROLE_ADMIN) 放进 SecurityContext
        │                                  （token 无效：直接返回 401 JSON，不再往下走）
        │
        ├─ SecurityConfig 授权规则          /api/auth/login 放行；其余 anyRequest().authenticated()
        │
        ├─ RateLimitInterceptor             按「用户名或 IP + URI」计数，超阈值 429
        │
        ├─ @PreAuthorize("hasRole('ADMIN')")  方法级授权：角色不够抛 AccessDeniedException → 403
        │
        └─ Controller                       用 Authentication 拿当前用户，返回业务数据
```

**RBAC（Role-Based Access Control）**：用户 → 角色 → 权限。

- 本工程只有两个角色：`USER`（登录即可的接口）、`ADMIN`（额外能进 `/api/admin/**`）。
- Spring Security 的约定：`hasRole('ADMIN')` 会自动补 `ROLE_` 前缀，所以代码里必须存 `ROLE_ADMIN`。
  前缀对不上是「登录成功但一直 403」的头号原因。
- 真实项目会把「角色-权限」做成表（用户表、角色表、权限表、关联表），本工程用枚举简化。
- **401 与 403 的区别**：401 = 我不知道你是谁（去登录）；403 = 我知道你是谁，但你不能看（提示无权限）。
  前端处理完全不同：401 跳登录页，403 弹提示。

## 动手任务

完整清单与验收方式见 [`src/main/java/com/javastudy/stage09/practice/MiddlewarePractice.md`](src/main/java/com/javastudy/stage09/practice/MiddlewarePractice.md)：

1. **用 Redis 存验证码**：`SETEX code:login:{phone} 300 xxxx`，一次一用，5 分钟过期，加 60 秒发送频率限制。
2. **把限流改成令牌桶**：桶容量 + 每秒补充速率，状态用 Redis Hash 存，补充与扣减用 Lua 保证原子。
3. **给缓存加随机过期时间防雪崩**：`60 + random(0,30)`，观察 key 不再同一秒集体消失。
4. **用 Redisson 替换手写锁**：`RLock#tryLock(waitTime, leaseTime)`，并写手写锁 vs Redisson 的对比说明。
5. **用 `@TransactionalEventListener` 保证最终一致**：事务**提交后**再删缓存，对比 `@EventListener` 的坑。

## 自测题

<details>
<summary>1. JWT 里能不能放手机号、余额？为什么登录接口要放行（permitAll）？</summary>

不能。JWT 的 payload 只是 base64url **编码**，不是加密，任何人拿到 token 都能解出里面的内容；
而且 token 会在客户端、日志、代理里流转，泄漏面很大。payload 只放「非敏感的标识类信息」：`sub`（用户 id）、`role`、`exp`、`jti`。
余额、手机号这类信息应该由服务端按 `sub` 去查。

登录接口必须 `permitAll`，否则形成「要先登录才能登录」的死循环，返回 401 而不是进入 `AuthController#login`。

</details>

<details>
<summary>2. 为什么本工程要关闭 CSRF、把 Session 设成 STATELESS？什么情况下必须把 CSRF 打开？</summary>

CSRF 攻击的成立条件是「浏览器会自动带上凭证（Cookie）」。
本工程的身份放在 `Authorization` 头里，由前端代码显式添加，浏览器不会自动携带，所以不存在 CSRF 攻击面，可以关掉。

`STATELESS` 表示不创建 HttpSession：身份完全由 token 携带，多实例部署无需会话共享，也不会有 session 超时/粘性问题。

**反过来**：如果哪天你把 token 存进 HttpOnly Cookie（为了防 XSS 窃取），身份就变成「浏览器自动携带」了，
此时必须重新打开 CSRF 防护，否则任何第三方站点都能借用户的 Cookie 发请求。

</details>

<details>
<summary>3. 缓存穿透、击穿、雪崩的区别？本工程用哪段代码防穿透？</summary>

- **穿透**：数据根本不存在（如 id=-1），缓存永远不命中，每次都打数据库。解法：缓存空值 / 布隆过滤器 / 参数校验。
- **击穿**：单个热点 key 过期瞬间，大量请求同时回源。解法：互斥锁（只放一个请求查库）、逻辑过期、热点 key 永不过期。
- **雪崩**：大批 key 同时过期，或 Redis 整体不可用。解法：TTL 加随机抖动、多级缓存、Redis 高可用、限流降级。

本工程在 `UserCacheService#getUser` 里：查库为空时写入 `__NULL__`（TTL 30 秒），
下次同样请求命中哨兵值直接返回 404，不打数据库。

</details>

<details>
<summary>4. 分布式锁的 value 为什么必须是 UUID？解锁为什么必须用 Lua？</summary>

场景：A 拿到锁（TTL 10s），但业务执行了 12 秒，锁在 10 秒时自动过期，B 立刻拿到锁。
A 执行完去解锁 —— 如果锁的 value 没有「持有者标识」，A 删掉的就是 B 的锁，C 又能在 B 还没结束时进来，互斥彻底失效。

用 UUID 做 value，解锁前比对「是不是我的」，就不会误删。

为什么必须 Lua：`GET` 判断和 `DEL` 删除是两条命令，两者之间锁可能刚好过期并被别人拿走，
于是「判断通过 → 删掉别人的锁」依然会发生。Lua 脚本在 Redis 内单线程原子执行，
「比对 + 删除」不可能被插入，这是唯一可靠的写法。

</details>

<details>
<summary>5. 为什么限流计数要放 Redis？Redis 挂了为什么又敢降级成本地计数？</summary>

放 Redis 的原因：限流是**全局约束**。如果每个实例各算各的，3 个实例就是 3 倍阈值，等于没限流。
`INCR` 是原子操作，多实例并发也不会算错；`EXPIRE` 让窗口自动归零，不用写清理任务。

敢降级的原因：这是一个**取舍**。Redis 挂了如果还硬要 503，等于「防刷组件把整个服务拖垮」，
代价远大于「短期限流精度下降」。降级后单机仍然能挡住绝大部分刷接口行为，服务保持可用。
如果业务对限流精度要求极高（比如计费接口），那就应该选择「拒绝服务」而不是降级 —— 关键是**有意识地选择**，而不是随缘。

</details>

<details>
<summary>6. 401 和 403 有什么区别？本工程里它们分别从哪里返回？</summary>

- **401 Unauthorized**：未认证 / 凭证无效（没带 token、token 过期、签名错）。语义是「我不知道你是谁，去登录」。
- **403 Forbidden**：已认证但无权限（角色不够）。语义是「我知道你是谁，但你不能看」。

本工程有两处出口，因为异常发生的位置不同：

1. **过滤器/安全链阶段**（未认证、token 无效）→ `SecurityConfig` 的 `AuthenticationEntryPoint`（401）
   与 `JwtAuthenticationFilter` 里手写的 401 JSON。此时还没有进 DispatcherServlet，全局异常处理管不到。
2. **Controller 方法调用阶段**（`@PreAuthorize` 不通过）→ `GlobalExceptionHandler#handleAccessDenied`（403）。
   这类异常发生在安全链之后，必须由 `@RestControllerAdvice` 接住，否则会变成 500。

</details>

<details>
<summary>7. 如果本机没装 Redis，本工程会怎样？为什么这样设计？</summary>

启动正常（Redis 是懒连接，不是启动就连）。运行时：

- 认证 / RBAC：不受影响。
- 缓存接口：捕获 `RedisConnectionFailureException` 后回源内存库，返回 `source=db-fallback`，并打印「怎么启动 Redis」的日志。
- 锁接口：返回 503 + 引导文案（拿不到锁就拒绝进临界区，宁可失败也不能超卖）。
- 限流：降级为本地 `ConcurrentHashMap` 计数，仍能生效。
- 全局异常处理里还兜了一层 `RedisConnectionFailureException → 503`，防止有漏网的分支把 500 堆栈甩给前端。

设计动机：**中间件是加速器和协调者，不是单点**。教学工程尤其要保证「克隆下来就能跑」，
否则学习者第一步就卡在装环境上。真实项目同样是这个思路：缓存降级、限流降级、开关降级。

</details>

<details>
<summary>8. 为什么「先更新数据库，再删除缓存」，而不是「更新缓存」或「先删缓存」？</summary>

- **更新缓存**：并发写会乱序（A 写库、B 写库、B 写缓存、A 写缓存 → 缓存停在 A 的旧值）；
  而且很多缓存值是需要多表聚合计算出来的，更新成本高、还可能是「写多读少」场景下的纯浪费。
- **先删缓存再更新库**：删完缓存到库更新完之间，有并发读会读到**旧值**并写回缓存，
  于是缓存长期是脏的（这个窗口可能比你想的长）。
- **先更新库再删缓存**：读请求最多在「库已更新、缓存还没删」的极小窗口里读到旧值，
  而且下一次读会回源纠正。业界公认这个顺序的不一致窗口最小。

残余风险：删缓存失败、主从延迟导致「回源读到从库旧值」。所以生产上还有延迟双删、订阅 binlog（Canal）异步补偿，
以及用 `@TransactionalEventListener(AFTER_COMMIT)` 保证「事务提交后才删」（见练习任务 5）。

</details>

## 验收标准

- [ ] 能用 `docker compose up -d` 起 Redis；也能在**不装 Redis**的情况正常启动服务，且认证功能完全可用。
- [ ] 登录 `admin/123456` 能拿到 token，`GET /api/auth/me` 能返回 `ROLE_ADMIN`。
- [ ] 不带 token 访问 `/api/profile` 返回 401（JSON），伪造 token 也返回 401，都不会出现 500 堆栈。
- [ ] `user/123456` 访问 `/api/admin/dashboard` 返回 403，`admin` 访问返回 200 —— 能解释这与 401 的区别。
- [ ] 缓存接口连续调两次，`source` 从 `db` 变成 `redis`；`redis-cli ttl` 能看到 TTL 在递减。
- [ ] 能说清穿透 / 击穿 / 雪崩的区别，并在代码里指出防穿透的空值哨兵。
- [ ] 并发 20 个请求扣库存，结果恰好是 10 个 200 + 10 个 400，库存不会变成负数。
- [ ] 快速打 60 次 `/api/profile` 能看到 429 与 `Retry-After` 头，`redis-cli keys 'rl:*'` 能看到计数 key。
- [ ] `mvn test` 全部通过（不需要 Redis）。
- [ ] 能用自己的话解释：JWT 为什么无状态、`hasRole` 为什么要 `ROLE_` 前缀、分布式锁为什么必须用 Lua 解锁。
- [ ] 完成 `practice/MiddlewarePractice.md` 中至少 3 个任务，其中任务 1、3 必须做。
