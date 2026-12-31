# Java 学习工程（前端工程师版）

按 [JAVA_LEARNING_ROADMAP.md](JAVA_LEARNING_ROADMAP.md) 的路线逐阶段落地，**每个阶段一个独立目录**，每个目录都有：

> 可视化导图：[JAVA_LEARNING_MINDMAP.html](JAVA_LEARNING_MINDMAP.html)（浏览器打开，可展开/折叠、搜索知识点、点文件名直达代码）
> Mermaid 版导图：[JAVA_LEARNING_MINDMAP.md](JAVA_LEARNING_MINDMAP.md)（GitHub / VS Code / Typora 中直接渲染）

- `README.md`：本节学习目标、文件导读、运行方式、动手任务、自测题（引导式学习的主体）
- `src/main/java/.../Main.java`：统一入口，按顺序跑完本节所有示例
- 若干 `Demo` 类：每个类只讲一个知识点，注释写清「为什么」而不只是「是什么」
- `practice/StageXXPractice.java`：留给你的 TODO 练习，与参考答案

## 目录

| 目录 | 对应阶段 | 内容 | 依赖 |
| --- | --- | --- | --- |
| `stage-01-basic` | 阶段 1 | 变量、运算符、流程控制、数组、方法、字符串入门 | 纯 JDK |
| `stage-02-oop` | 阶段 2 | 封装、继承、多态、接口与工厂、equals/hashCode、枚举、内部类、反射与注解 | 纯 JDK |
| `stage-03-corelib` | 阶段 3 | 字符串、BigDecimal、日期、集合、HashMap 原理、泛型、异常、IO、NIO | 纯 JDK |
| `stage-04-concurrency` | 阶段 4 | 线程、synchronized/volatile、锁、线程池、并发工具、CompletableFuture、虚拟线程、JVM 基础 | 纯 JDK |
| `stage-05-modernjava` | 阶段 5 | Lambda、Stream、Optional、Record、sealed、switch 模式匹配、文本块 | 纯 JDK |
| `stage-06-database` | 阶段 6 | SQL 脚本与练习题、JDBC CRUD/事务、手写迷你 ORM（理解 MyBatis 原理） | 纯 JDK；JDBC 部分需 MySQL |
| `stage-07-web` | 阶段 7 | 内嵌 Tomcat + Servlet、Filter、Listener、REST + JSON、统一响应 | Tomcat / Jackson |
| `stage-08-springboot` | 阶段 8 | Spring Boot 3 + MyBatis + H2：IoC、AOP、参数校验、全局异常、事务、拦截器、事件、异步、定时任务 | Spring Boot 3、H2（免安装） |
| `stage-09-middleware` | 阶段 9 | Redis 缓存与分布式锁、JWT + Spring Security、限流、JUnit/MockMvc 测试、docker-compose | Spring Boot 3、Redis |

> 阶段 10~12 暂不铺代码（需要多服务、外部基础设施或长期投入），任务清单与验收标准分别见：
> [stage-10-microservice/README.md](stage-10-microservice/README.md)、[stage-11-project/README.md](stage-11-project/README.md)、[stage-12-advanced/README.md](stage-12-advanced/README.md)。

## 环境要求

- JDK 21+（`java -version` 确认；阶段 4 的虚拟线程、阶段 5 的模式匹配都要求 21）
- Maven 3.9+（阶段 6 之后必须；阶段 1~5 也可以只用 `javac`）
- MySQL 8（仅阶段 6 的 JDBC 部分）、Redis 7（仅阶段 9）

## 运行方式

### 方式一：Maven（推荐）

```bash
# 编译全部（阶段 1~5 无外部依赖，可先只装这几个模块）
mvn -q clean compile

# 运行某个阶段的入口（以阶段 1 为例）
java -cp stage-01-basic/target/classes com.javastudy.stage01.Main

# 只构建并运行 Spring Boot 阶段
mvn -q -pl stage-08-springboot -am spring-boot:run
```

### 方式二：不装 Maven，只用 JDK（阶段 1~5、阶段 6 的迷你 ORM 部分）

```bash
cd stage-01-basic
find src/main/java -name "*.java" > sources.txt
javac -encoding UTF-8 -d out @sources.txt
java -cp out com.javastudy.stage01.Main
```

## 学习流程（每个阶段都按这个来）

1. 先读本阶段 `README.md` 的「学习目标」与「文件导读」，知道要看什么。
2. 按 `Main.java` 里的顺序运行，边跑边对照控制台输出读注释。
3. 读完一个 Demo，回到 `practice/StageXXPractice.java` 完成对应的 TODO。
4. 全部 TODO 通过后，做 README 末尾的「自测题」——讲不清就回去重读。
5. 通过「验收标准」后再进入下一阶段。

## 代码约定

- 包名：`com.javastudy.stageXX`，子包按知识点划分（`collection`、`concurrency`、`jdbc` …）。
- 类名：`XxxDemo` 是可运行示例，`XxxPractice` 是练习，`Main` 是阶段入口。
- 注释风格：类头写「本节目标 / 阅读顺序 / 观察点」，方法内解释取舍与坑，不用无信息量的注释。
- 示例尽量**不引入额外依赖**，保证你能用最少的工具跑起来；必须引入依赖的地方（Spring Boot、Redis）在对应 README 里写清如何启动。
