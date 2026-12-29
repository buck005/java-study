# 阶段 8 动手任务清单

> 用法：每项任务都写了「目标」「改哪里」「验收方式」。
> 建议按顺序做，前 3 项训练 Spring MVC + MyBatis 的基本功，
> 第 4 项训练事务，第 5 项训练配置迁移，第 6 项训练事件机制。
> 做之前先 `mvn spring-boot:run` 把项目跑起来，确认基线是通的。

---

## 任务 1：给用户列表加分页排序参数

**目标**：让列表接口支持 `?sortBy=age&order=desc`，理解「排序字段不能直接用 `${}` 拼接」这条安全红线。

**改哪里**

1. `dto/UserQuery.java`：新增 `sortBy`（默认 `id`）、`order`（默认 `asc`）两个字段；
   在 `normalize()` 里做白名单校验 —— 只允许 `id / name / age / created_at / status`，
   order 只允许 `asc / desc`，非法值直接回落成默认值（不要抛 500）。
2. `mapper/UserMapper.java`：`selectPage` 的 `ORDER BY` 改成 `${sortBy} ${order}`。
   **必须**先有第 1 步的白名单，否则就是 SQL 注入漏洞（`?sortBy=id;DROP TABLE users`）。
3. `controller/UserController.java`：`page()` 里接收 `@RequestParam(defaultValue = "id") String sortBy`
   和 `@RequestParam(defaultValue = "asc") String order`，塞进 `UserQuery`。
4. 结论要写进注释：`#{}` 是预编译占位符（安全），`${}` 是字符串替换（危险），
   只有「表名/列名/排序方向」这类结构性参数才用 `${}`，且必须白名单。

**验收方式**

```bash
# 年龄降序，第一条应该是 40 岁的赵敏
curl -s "http://localhost:8080/api/users?page=1&size=3&sortBy=age&order=desc" \
  -H "X-Token: javastudy-token-2026"

# 非法排序字段应被白名单挡回 id 升序，而不是报错
curl -s "http://localhost:8080/api/users?sortBy=1;drop%20table%20users" \
  -H "X-Token: javastudy-token-2026"
```

---

## 任务 2：新增「按年龄区间查询」

**目标**：练习「动态 SQL + 多条件组合」，并体会「参数校验应该在哪一层做」。

**改哪里**

1. `dto/UserQuery.java`：新增 `minAge`、`maxAge`（`Integer`，可空）；`normalize()` 里校验
   `minAge > maxAge` 时交换或抛 `BizException(PARAM_ERROR, "年龄区间不合法")`。
2. `mapper/UserMapper.java`：在 `selectPage` 和 `countByKeyword` 的 `<where>` 里各加两段 `<if>`：

   ```xml
   <if test="minAge != null"> AND age &gt;= #{minAge} </if>
   <if test="maxAge != null"> AND age &lt;= #{maxAge} </if>
   ```

   注意 XML 里 `<` 必须写成 `&lt;`、`>` 写成 `&gt;`，否则解析器会把它们当成标签。
   **两处条件必须完全一致**，否则会出现「总数 5 条但翻页只有 3 条」的错乱。
3. 更优雅的做法（可选）：把重复条件抽成 `<sql id="pageCondition">`，
   两处都用 `<include refid="pageCondition"/>`，改一次两处生效。

**验收方式**

```bash
# 只要 25~35 岁，逐条核对返回的 age 是否都在区间内
curl -s "http://localhost:8080/api/users?minAge=25&maxAge=35&size=20" \
  -H "X-Token: javastudy-token-2026"

# 非法区间应返回 400 + code=40001
curl -s -i "http://localhost:8080/api/users?minAge=50&maxAge=20" \
  -H "X-Token: javastudy-token-2026" | head -20
```

---

## 任务 3：让 @LogExecution 只记录慢请求

**目标**：理解切面「条件放行」的思想 —— 不是所有方法都要打日志，日志本身也是成本。

**改哪里**

1. `annotation/LogExecution.java`：新增属性 `long slowMs() default 0;`
   （0 表示不限制，永远打印）。
2. `aop/LogAspect.java`：`around()` 里先算出 `costMs`，再决定要不要打日志：
   - `slowMs <= 0` 或 `costMs >= slowMs`：正常打 info；
   - 否则只打 debug（`log.debug(...)`），把控制台留给真正值得关注的请求。
3. 给 `UserController.create` 改成 `@LogExecution(value = "创建用户", slowMs = 50)`，
   人为在 `UserServiceImpl.create` 里 `Thread.sleep(80)` 验证「慢请求一定有日志」，
   验证完记得把 sleep 删掉。
4. 思考题（写进注释即可）：日志切面加了 `@Order(1)`，事务切面加了 `@Order(2)`，
   日志里的耗时包含事务提交时间吗？（答：@Order 数字小的在外层，会被包含进来）

**验收方式**

- 连续调 10 次 `GET /api/users`，控制台只应看到很少的 `[AOP]` info 行；
- 调「加了 sleep 的创建接口」，必定能看到 `[AOP] 创建用户 ... 耗时=8xms`；
- 把日志级别改成 `com.javastudy.stage08: info`，慢请求日志仍然可见，普通请求的 debug 日志消失。

---

## 任务 4（事务）：故意制造一次回滚

**目标**：亲手验证 `@Transactional(rollbackFor = Exception.class)` 到底救了你什么。

**改哪里**

在 `UserServiceImpl.create` 的 `insert` 之后、`publishEvent` 之前加一行：

```java
if (request.getName().startsWith("rollback")) {
    throw new IllegalStateException("人为制造异常，验证事务回滚");
}
```

**验收方式**

```bash
# 1) 记录当前总数
curl -s "http://localhost:8080/api/users?size=1" -H "X-Token: javastudy-token-2026"
#    记下 data.total，假设是 10

# 2) 用 rollback 开头的名字创建
curl -s -X POST http://localhost:8080/api/users \
  -H "X-Token: javastudy-token-2026" -H "Content-Type: application/json" \
  -d '{"name":"rollback张三","email":"r@example.com","age":20}'
#    预期：500 + code=50000（兜底异常处理器）

# 3) 再查总数，仍然是 10 —— 说明 insert 被回滚了
curl -s "http://localhost:8080/api/users?size=1" -H "X-Token: javastudy-token-2026"
```

进阶（理解"只回滚了一部分"是怎么发生的）：把 `@Transactional` 从 `create` 上临时删掉，
重复上面三步，第 3 步的总数会变成 11 —— 这就是「事务没生效」的现场。

---

## 任务 5：把 H2 换成 MySQL

**目标**：理解「换数据库到底要改几处」，并踩一遍真实迁移的坑。

**改哪里**

1. `pom.xml`：把 `com.h2database:h2` 换成

   ```xml
   <dependency>
       <groupId>com.mysql</groupId>
       <artifactId>mysql-connector-j</artifactId>
       <scope>runtime</scope>
   </dependency>
   ```

2. `application.yml`：

   ```yaml
   spring:
     datasource:
       url: jdbc:mysql://localhost:3306/javastudy?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false
       driver-class-name: com.mysql.cj.jdbc.Driver
       username: root
       password: 你的密码
     h2:
       console:
         enabled: false
   ```

3. 先手动建库：`CREATE DATABASE javastudy DEFAULT CHARACTER SET utf8mb4;`
4. `schema.sql` 按 MySQL 习惯补上 `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4`（可选）；
   `data.sql` 每次启动都会执行，重复启动会因 `name` 唯一约束报错 —— 两个选择：
   把 `spring.sql.init.mode` 改成 `never`（手动导入一次），或在脚本里先 `DELETE FROM users;`。

**验收踩坑清单（逐条确认）**

- [ ] 驱动类名是 `com.mysql.cj.jdbc.Driver`（老的 `com.mysql.jdbc.Driver` 已废弃）
- [ ] URL 带 `serverTimezone=Asia/Shanghai`，否则时间可能差 8 小时
- [ ] 端口 3306 已启动，`mysql -uroot -p` 能连上
- [ ] 第一次跑 `mvn spring-boot:run` 不报 `Table 'javastudy.users' doesn't exist`
- [ ] 中文不乱码（库、表、连接三处编码都要对）
- [ ] 重复启动两次不报 `Duplicate entry`（这是数据脚本幂等性问题，不是代码 bug）

---

## 任务 6：用 @TransactionalEventListener 改造成「事务提交后发邮件」

**目标**：理解「事务未提交就发邮件」会带来什么脏数据，并把它修掉。

**改哪里**

`listener/UserEventListener.java`：把 `@EventListener` 换成

```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void onUserCreated(UserCreatedEvent event) { ... }
```

**验收方式**

1. 正常创建用户，日志里应出现「[事件] 收到 UserCreatedEvent」且**在** MyBatis 的 commit 日志之后；
2. 用任务 4 的 `rollback` 名字创建用户（事务回滚），此时**不应**出现「[事件] 收到 UserCreatedEvent」，
   也不应发出欢迎邮件 —— 这就是 AFTER_COMMIT 的价值；
3. 思考题：改成 AFTER_COMMIT 后，如果监听器里要写库（比如记录一封邮件发送日志），
   为什么必须加 `@Transactional(propagation = Propagation.REQUIRES_NEW)`？
   （答：此时原事务已提交，连接可能已归还，没有新事务的话这条 insert 会在自动提交模式下单独执行，
   或者直接抛「no transaction in progress」；显式 REQUIRES_NEW 才有明确边界）

---

## 加分任务（选做）

1. 给 `Result` 加一个 `traceId` 字段，用 Filter 给每个请求生成 UUID 并放进 MDC，
   让同一请求的所有日志都带上同一个 traceId（生产排障必备，前端对照：requestId）。
2. 用 `@ControllerAdvice` + `ResponseBodyAdvice` 把所有 `Result` 统一包装一层，
   让 Controller 只返回裸对象（体会一下「在哪里做统一包装」的取舍）。
3. 把 `LogAspect` 改成同时支持类级别注解（`@within` 切入点），理解 `@annotation` 与 `@within` 的区别。
4. 给 `ScheduledTasks` 加 `@Async` 与自定义 `ThreadPoolTaskScheduler`，观察多任务是否还会互相阻塞。
