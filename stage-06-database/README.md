# 阶段 6：数据库与持久化（SQL / 索引 / JDBC / 事务 / ORM）

> 面向「写过 SQL 但不深、有前端 ORM（Prisma / TypeORM）经验」的读者。
> **本阶段不需要任何前端/框架知识**；JDBC 部分需要 MySQL，没有 MySQL 也能学（见下文「没有数据库怎么学」）。

## 学习目标

学完这一节，你应该能：

1. 设计一个电商场景的核心表（用户、账户、分类、商品、库存、订单、订单明细），并说清每张表的索引为什么这么建。
2. 手写 20 条常见业务查询：单表条件、排序分页、聚合分组 + `HAVING`、多表 `JOIN`、子查询、`EXISTS`、窗口函数。
3. 用 `EXPLAIN` 判断一条 SQL 有没有走索引，说得出 `type / key / rows / Extra` 各自意味着什么，并解释几种典型索引失效场景。
4. 用原生 JDBC 完成 CRUD：`DriverManager` 连接、`PreparedStatement`、`ResultSet` 映射、`try-with-resources` 关闭顺序、批量操作。
5. 用 JDBC 事务做转账：`setAutoCommit(false)`、`commit / rollback`、`Savepoint` 部分回滚，并知道为什么「先查余额再扣」会出事故。
6. 说清 SQL 注入的原理，以及 `PreparedStatement` 为什么能防住；对应到 MyBatis 的 `#{}` 与 `${}`。
7. 用「注解 + 反射」手写一个迷你 ORM（实体转 insert、结果集转实体、按 id 查询），从而真正理解 MyBatis 在做什么。

## 文件导读

| 文件 | 对应知识点 | 核心观察点 |
| --- | --- | --- |
| `src/main/java/com/javastudy/stage06/Main.java` | 阶段入口 | 步骤 1 学习地图 + 数据库准备；步骤 2 迷你 ORM；步骤 3 注入原理 + 真实 JDBC；步骤 4 练习答案 |
| `src/main/resources/sql/schema.sql` | 7 张表的 DDL | 每张表上方注释写了「设计理由 + 索引选择原因」；逻辑删除、金额精度、为什么不用物理外键 |
| `src/main/resources/sql/data.sql` | 模拟数据 | 含待支付、已取消、下架、库存告急、无订单用户等「不完美数据」 |
| `src/main/resources/sql/queries.sql` | 20 条查询 + 5 个 EXPLAIN | 每题「题目 + 参考答案 + 一句话解释」；EXPLAIN 部分讲最左前缀与索引失效 |
| `miniorm/annotation/Table.java`、`Column.java`、`Id.java` | 自定义注解 | 必须是 `RetentionPolicy.RUNTIME`，否则框架读不到 |
| `miniorm/SimpleOrm.java` | 迷你 ORM 核心 | 实体 → INSERT、id → SELECT、实体 → UPDATE、`ResultSet` → 实体（`mapRow`） |
| `miniorm/entity/User.java` | 可被 ORM 处理的实体 | 无参构造 + 私有字段 + 注解 + getter/setter；这里**不能**用 record |
| `miniorm/MiniOrmDemo.java` | 演示 + 原理总结 | 每一步都打印生成的 SQL；最后说明这套机制就是 MyBatis 的核心 |
| `jdbc/DbConfig.java` | 配置集中管理 | 只从环境变量读，`isConfigured()` 是「优雅降级」的开关，日志不打印密码 |
| `jdbc/JdbcCrudDemo.java` | JDBC CRUD | 自增主键回填、`ResultSet` 映射、批量 `addBatch`、资源关闭、异常分类引导 |
| `jdbc/TransactionDemo.java` | 事务 | 转账失败回滚、保存点、`balance = balance - ?` 为什么必须在 SQL 里算 |
| `jdbc/SqlInjectionDemo.java` | SQL 注入 | 只打印 SQL 不执行；对比拼接与预编译，讲清 `#{}` 与 `${}` |
| `practice/Stage06Practice.java` | 练习 + 答案 | 5 条 SQL、分页查询、给 MiniORM 加 delete、5 道索引/事务自测题 |
| `pom.xml` | 模块定义 | 只加 `mysql-connector-j`，`scope=runtime`（编译期不需要驱动） |

## MySQL 准备（可选，但没有它学不到 JDBC 那部分）

> 需要 MySQL 8（5.7 也能跑，但窗口函数要 8.0+，`queries.sql` 第 16、17 题依赖它）。

1. **安装并启动 MySQL 8**

   ```bash
   # macOS
   brew install mysql && brew services start mysql

   # 或者用 Docker（推荐，不污染本机）
   docker run -d --name study-mysql -p 3306:3306 \
     -e MYSQL_ROOT_PASSWORD=root123 -e MYSQL_DATABASE=javastudy mysql:8.0
   ```

2. **建库建表**（`schema.sql` 里已包含 `CREATE DATABASE javastudy` 与 `USE javastudy`）

   ```bash
   cd stage-06-database
   mysql -u root -p < src/main/resources/sql/schema.sql
   ```

3. **灌入模拟数据**

   ```bash
   mysql -u root -p javastudy < src/main/resources/sql/data.sql
   ```

4. **跑查询练习**（也可以只把 `queries.sql` 贴进客户端一条条执行）

   ```bash
   mysql -u root -p javastudy < src/main/resources/sql/queries.sql
   ```

5. **设置环境变量**（程序只从这里读连接信息，代码里没有密码）

   ```bash
   export DB_URL='jdbc:mysql://localhost:3306/javastudy?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true'
   export DB_USER='root'
   export DB_PASSWORD='你的密码'
   ```

   Windows PowerShell：

   ```powershell
   $env:DB_URL='jdbc:mysql://localhost:3306/javastudy?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true'
   $env:DB_USER='root'
   $env:DB_PASSWORD='你的密码'
   ```

   > 在 IDE 里运行要在 Run Configuration 的 **Environment variables** 里单独配置，终端里 `export` 的变量 IDE 不一定继承。

6. **验证**：重新运行 `Main`，步骤 3 会打印连接成功与数据库版本，然后执行增删改查与转账演示。

### 没有数据库怎么学

完全可行，按这个顺序：

1. 读 `schema.sql` 的表设计注释与索引理由（这是最值钱的部分）；
2. 把 `queries.sql` 贴到任意在线 MySQL 练习环境（或 Docker 一次性起一个）跑；
3. 认真读完 **步骤 2 的迷你 ORM**——它不需要数据库，却把 MyBatis 的核心原理讲完了；
4. 读 `SqlInjectionDemo`（也不需要数据库），理解 `#{}` 与 `${}` 的差别；
5. `Main` 在检测不到 `DB_URL` 时会打印详细引导并**跳过** JDBC 部分，不会报错中断。

## 运行方式

```bash
# 在模块目录内执行（会顺带下载 mysql-connector-j，JDBC 部分才跑得起来）
cd stage-06-database
mvn -q clean compile
java -cp target/classes com.javastudy.stage06.Main
```

> 等其它阶段的模块都建好之后，也可以在工程根目录执行
> `mvn -q -pl stage-06-database compile` 与 `java -cp stage-06-database/target/classes com.javastudy.stage06.Main`。

只用 JDK（不装 Maven）：

```bash
cd stage-06-database
find src/main/java -name "*.java" > sources.txt
javac -encoding UTF-8 -d out @sources.txt
java -cp out com.javastudy.stage06.Main
```

> 只用 JDK 的方式**不会**加载 MySQL 驱动，所以 JDBC 部分会因为「找不到驱动」被跳过——想看真实连库请用 Maven 方式（`mysql-connector-j` 是 runtime 依赖，`mvn compile` 后已下载到本地仓库，可用 `mvn dependency:build-classpath` 拿到 classpath）。

## MyBatis 与 JDBC 的关系（先建立这张心智模型）

一句话：**JDBC 是标准，MyBatis 是 JDBC 之上的封装。**

| 你在 MyBatis 里写的 | 框架底层实际做的 JDBC 操作 |
| --- | --- |
| `@Mapper interface UserMapper` | 动态代理生成实现类（`SqlSession.getMapper`） |
| `@Select("select * from user where id = #{id}")` | 解析注解/XML → 得到 SQL 模板 → `conn.prepareStatement(...)` |
| `#{id}` | `ps.setLong(1, id)`，`?` 占位，防注入 |
| `${orderBy}` | 字符串替换，直接拼进 SQL，**有注入风险** |
| 方法返回 `User` | `ResultSet` → 反射 set 字段（就是本阶段的 `SimpleOrm.mapRow`） |
| `SqlSession` | 一次会话：一个 `Connection` + 一级缓存 + 事务边界 |
| `@Transactional`（阶段 8） | 等价于 `setAutoCommit(false)` + 成功 commit / 异常 rollback |

所以本阶段的顺序是刻意的：**先手写 JDBC（知道底下多苦）→ 再手写迷你 ORM（知道框架怎么省事）→ 阶段 8 用 MyBatis 时才知道每一步在做什么。**

与前端 ORM 的对照（帮助理解定位差异）：

| 概念 | Prisma / TypeORM | 本阶段 |
| --- | --- | --- |
| 表结构定义 | `schema.prisma` / `@Entity` 装饰器 | `schema.sql`（DDL 是唯一事实来源） |
| 字段映射 | `@Column()` | `miniorm/annotation/Column.java` |
| 主键 | `@PrimaryGeneratedColumn()` | `miniorm/annotation/Id.java`（`autoIncrement`） |
| 查询 | `prisma.user.findUnique({...})` | `JdbcCrudDemo.findById` 那条带 `?` 的 SQL |
| 迁移 | `prisma migrate` | 手写 `schema.sql`（阶段 8 之后可接 Flyway） |
| 事务 | `prisma.$transaction([...])` | `setAutoCommit(false)` + `commit/rollback` |
| 类型安全 | 编译期生成类型 | Java 实体类 + 泛型（编译期检查） |

## 动手任务

1. **SQL 关**：把 `queries.sql` 里的 20 题先在纸上写，再看答案；重点复现第 10 题（`COUNT(o.id)` vs `COUNT(*)` 的 LEFT JOIN 坑）和第 16 题（窗口函数取 Top3）。
2. **EXPLAIN 关**：对第 5 个 EXPLAIN 练习里的三条 SQL 分别执行 `EXPLAIN`，把 `type / key / rows / Extra` 抄下来，然后按注释里的改写方式改一条，观察 `key` 与 `rows` 的变化。
3. **索引关**：给 `orders` 表加一个你认为需要的索引，说明它服务哪条 SQL；再删掉一个你认为多余的索引，说明理由。
4. **JDBC 关**：在 `JdbcCrudDemo` 里增加「按城市分页查询」（`LIMIT ?, ?`）与「按 id 软删除」（`UPDATE ... SET deleted = 1`），并打印 `executeUpdate` 的返回值。
5. **事务关**：把 `TransactionDemo` 的扣款改成「先 `SELECT balance` 再 `UPDATE`」，然后在两个终端并发跑，观察余额被覆盖的现象（经典丢失更新）。
6. **ORM 关**：给 `SimpleOrm` 增加 `deleteById`（参考答案见 `Stage06Practice` 注释），并给它增加一个 `findAll(Class<T>)`。
7. **练习关**：完成 `practice/Stage06Practice.java` 的 5 条 SQL 与两个代码任务，再回答底部 5 道自测题。

## 自测题

<details>
<summary>1. 为什么金额字段用 DECIMAL 而不是 DOUBLE？Java 侧对应什么类型？</summary>

`DOUBLE` 是二进制浮点，无法精确表示 0.1 这类十进制小数（和 JS 里 `0.1 + 0.2 !== 0.3` 同源），累计计算会出现分位误差。金额必须精确，所以用 `DECIMAL(12,2)`。Java 侧对应 `BigDecimal`，并且要用 `BigDecimal` 的 `add/subtract/multiply` 而不是 `+ - *`，除法必须指定精度与舍入模式。
</details>

<details>
<summary>2. 为什么 `WHERE DATE(created_at) = '2026-12-25'` 走不了索引？怎么改？</summary>

B+ 树索引存的是列的原始值，列被函数包住后，数据库无法用索引定位（只能逐行计算函数再比较）。改写成范围条件即可：

```sql
WHERE created_at >= '2026-12-25 00:00:00' AND created_at < '2026-12-26 00:00:00'
```

同理，`WHERE phone = 13800000001`（列为 VARCHAR）会触发隐式类型转换，也会让索引失效。
</details>

<details>
<summary>3. 复合索引 (user_id, created_at) 的最左前缀是什么意思？</summary>

索引按 `(user_id, created_at)` 的顺序排列，所以只能从最左列开始连续使用：`WHERE user_id = ?`、`WHERE user_id = ? AND created_at >= ?` 都能用；`WHERE created_at >= ?` 单独使用不行（除非优化器走索引跳跃扫描，不要依赖）。这也是 `schema.sql` 里额外给 `created_at` 建单列索引的原因，以及把 `(user_id, created_at)` 而不是 `(created_at, user_id)` 作为「我的订单」索引的原因——它同时满足过滤与排序，避免 `Using filesort`。
</details>

<details>
<summary>4. `LEFT JOIN` 统计订单数时，`COUNT(*)` 和 `COUNT(o.id)` 有什么区别？</summary>

`COUNT(*)` 数「结果集行数」，`LEFT JOIN` 会为没有匹配的右表补一行 NULL，所以一单都没下的用户也会被数成 1；`COUNT(o.id)` 数「非 NULL 值」，没有订单时 `o.id` 是 NULL，结果为 0。正确写法是 `COUNT(o.id)`。另外「右表的过滤条件」要写在 `ON` 里而不是 `WHERE` 里，否则 `LEFT JOIN` 会退化成 `INNER JOIN`。
</details>

<details>
<summary>5. 为什么余额扣减必须写在一条 UPDATE 里？</summary>

「先 `SELECT balance` 再 `UPDATE balance = 新值`」在并发下会丢失更新：两个请求读到同一个余额，各自算完写回，只有最后一次生效，等于少扣一次钱（超卖/透支）。把减法交给数据库：

```sql
UPDATE account SET balance = balance - ? WHERE id = ? AND balance >= ?
```

同一条 SQL 内部对行加锁，InnoDB 保证同一行的更新串行；`balance >= ?` 让余额不足时受影响行数为 0，应用据此判断失败。
</details>

<details>
<summary>6. `PreparedStatement` 为什么能防 SQL 注入？MyBatis 的 `#{}` 与 `${}` 有什么区别？</summary>

预编译把「SQL 结构」和「参数值」分成两步：先编译带 `?` 的模板，再把参数当作数据绑定进去。参数永远是值，不可能变成 SQL 语法（引号、`OR 1=1`、分号都只是字符串内容）。MyBatis 的 `#{}` 就是 `?` + `setXxx`，安全；`${}` 是字符串替换（拼接），可以注入，只能用于「不能参数化」的位置（表名、`ORDER BY` 列名、`LIMIT` 数值），且必须白名单校验。
</details>

<details>
<summary>7. 事务的 ACID 分别靠什么保证？MySQL 默认隔离级别是什么？</summary>

A（原子性）：`undo log`，回滚时反向操作；C（一致性）：由 A、I、D 加上业务约束共同保证；I（隔离性）：锁 + MVCC；D（持久性）：`redo log`（先写日志再刷盘，崩溃可恢复）。InnoDB 默认隔离级别是 `REPEATABLE READ`，靠 MVCC 的一致性读视图实现「同一事务里多次快照读结果一致」，并用间隙锁在很大程度上避免幻读。
</details>

<details>
<summary>8. 手写迷你 ORM 之后，说说 MyBatis 到底帮你做了什么？</summary>

MyBatis 做的是「把 JDBC 模板代码 + 映射代码自动化」：

1. 读注解/XML 得到 SQL 与参数映射（`MappedStatement`）；
2. 通过动态代理把 `Mapper` 接口方法变成「找 SQL → 绑参数 → 执行」；
3. 用 `PreparedStatement` 绑定参数（防注入），执行并把 `ResultSet` 反射映射成实体；
4. 管理 `SqlSession`（连接、事务、一级缓存）与二级缓存；
5. 提供插件机制扩展分页、日志、SQL 改写。

本阶段的 `SimpleOrm` 覆盖了第 1、3 步的核心，`SqlSession` 这一层留给阶段 8 的 Spring 事务一起理解。
</details>

## 验收标准

- [ ] 能画出本阶段 7 张表的关系图，并解释 `orders` 表三个索引分别服务哪条 SQL。
- [ ] `queries.sql` 的 20 条查询能独立写出至少 15 条，第 10、16 题的坑能讲清。
- [ ] 能对任意一条 SQL 执行 `EXPLAIN`，说出 `type=ALL`、`Using filesort`、`Using index` 的含义与改法。
- [ ] 能用 JDBC 完成一次带自增主键回填的插入 + 条件查询 + 批量插入，资源全部用 `try-with-resources` 关闭。
- [ ] 能解释转账事务为什么必须关掉自动提交，并说出 `Savepoint` 的适用场景。
- [ ] 能说清 `#{}` 与 `${}` 的区别，以及为什么 `ORDER BY` 的列名不能参数化。
- [ ] 能不看代码讲出迷你 ORM 的四步：读注解 → 反射取值 → 拼 SQL → 映射结果。
- [ ] `Main` 在「没有 MySQL」和「有 MySQL」两种环境下都能完整跑完（前者自动跳过并打印引导）。

完成后进入 [阶段 7：Web 与 HTTP 基础](../stage-07-web/README.md)。
