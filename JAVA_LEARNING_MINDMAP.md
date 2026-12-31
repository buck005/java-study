# Java 学习路线 · 思维导图（Mermaid 版）

> 与 [JAVA_LEARNING_ROADMAP.md](JAVA_LEARNING_ROADMAP.md)、各阶段代码一一对应。
> 可直接在 GitHub / GitLab / VS Code（装 Markdown Preview Mermaid Support）/ Typora / 语雀 中渲染。
> 可交互版本见 [JAVA_LEARNING_MINDMAP.html](JAVA_LEARNING_MINDMAP.html)。

---

## 一、总览

```mermaid
mindmap
  根((Java 学习路线))
    阶段0 环境与工具链
      JDK 21 LTS
      IDEA 调试
      Maven 坐标与生命周期
      Git 与编码规范
    阶段1 语法基础
      变量与类型
      运算符
      流程控制
      数组
      方法与值传递
      字符串入门
    阶段2 面向对象
      封装
      继承与抽象类
      多态与接口
      工厂与策略
      equals 与 hashCode
      枚举
      内部类
      反射与注解
    阶段3 核心类库
      String
      包装类与 BigDecimal
      日期时间
      List Set Map
      HashMap 原理
      迭代器与 fail-fast
      泛型与擦除
      异常体系
      IO 与 NIO
    阶段4 并发与 JVM
      线程基础
      原子性与可见性
      死锁
      ReentrantLock 与 Condition
      线程池
      ThreadLocal
      并发工具
      CompletableFuture
      虚拟线程
      JVM 内存与类加载
    阶段5 现代Java
      Lambda 与函数式接口
      Stream
      Optional
      Record
      sealed 与模式匹配
      文本块
    阶段6 数据库
      MySQL 表设计
      SQL 与索引
      事务与锁
      JDBC
      SQL 注入与防护
      迷你 ORM
    阶段7 Web与HTTP
      内嵌 Tomcat
      Servlet 生命周期
      REST 接口
      Filter
      Listener
      JSON 与统一响应
    阶段8 Spring全家桶
      IoC 与 DI
      Spring MVC
      参数校验
      全局异常
      MyBatis 持久层
      声明式事务
      拦截器与跨域
      AOP
      事件 异步 定时
      MockMvc 测试
    阶段9 中间件与工程化
      JWT 认证
      Spring Security
      RBAC 权限
      Redis 缓存
      分布式锁
      限流
      单元与接口测试
      Docker 部署
    阶段10 微服务
      服务拆分边界
      注册与配置中心
      OpenFeign
      Gateway 网关
      分布式事务
      链路追踪
    阶段11 综合实战
      后台管理系统 API
      完整业务系统
      交付物清单
    阶段12 进阶方向
      框架源码
      性能与调优
      分布式纵深
      云原生
      其他生态
```

---

## 二、学习流程（每个阶段都执行一遍）

```mermaid
flowchart TD
    A[读本阶段 README 的学习目标与文件导读] --> B[运行 Main 按步骤观察输出]
    B --> C[对照注释理解为什么这么写]
    C --> D[完成 practice 中的 TODO]
    D --> E[对照参考答案 找出差异]
    E --> F[做自测题 口述答案]
    F -->|讲不清| C
    F -->|讲得清| G[通过阶段验收]
    G --> H[进入下一阶段]
```

---

## 三、阶段详解

### 阶段 0　环境与工具链

```mermaid
mindmap
  阶段0 环境与工具链
    目标
      能编译 能打包 能调试 能提交
      jar 与 war 的区别
    JDK
      21 LTS 推荐
      25 LTS 可选
      LTS 与 EA 的区别
      JAVA_HOME 与 PATH
    IDEA
      断点与条件断点
      Evaluate Expression
      多线程 Debug
    Maven
      坐标 groupId artifactId version
      pom 与依赖作用域
      生命周期 clean compile test package
      dependency tree 排冲突
      镜像源配置
    Git 与规范
      分支策略
      gitignore 排除 target
      命名与包结构
      Javadoc
      阿里巴巴开发手册
```

---

### 阶段 1　语法基础　`stage-01-basic`

```mermaid
mindmap
  阶段1 语法基础
    变量与数据类型
      8 种基本类型
      字面量与下划线
      自动与强制转换
      int 溢出
      var 类型推断
      字段与局部变量默认值
    运算符
      整数除法与负数取模
      自增自减陷阱
      逻辑短路
      位运算与权限位
      三元表达式拆箱 NPE
      instanceof 模式匹配
    流程控制
      if else
      switch 穿透
      switch 表达式与 yield
      for while do-while
      break continue
      带标签的 break
    数组
      一维与锯齿二维
      Arrays 工具类
      越界异常
      数组是对象
    方法
      重载与静态分派
      可变参数与 null 坑
      递归与迭代对比
      值传递四组对照
    字符串入门
      不可变性
      常量池与双等号陷阱
      编译期折叠
      循环拼接代价
      StringBuilder 对比
    动手练习 6 题
      闰年判断
      九九乘法表
      去重并排序
      单词反转
      递归斐波那契
      二维数组转置
```

---

### 阶段 2　面向对象　`stage-02-oop`

```mermaid
mindmap
  阶段2 面向对象
    封装
      private 字段
      构造器校验
      setter 业务校验
      final 字段
      toString
    继承与抽象类
      extends 与 Override
      super 调用
      抽象类模板方法
      多态数组
      向上与向下转型
      ClassCastException
    接口与多态
      抽象方法
      default 方法
      static 方法
      面向接口编程
      工厂加策略替代 if-else
      运行时扩展渠道
    Object 契约
      双等号与 equals
      只重写 equals 的后果
      hashCode 与哈希桶
      Integer 缓存区间
      Objects.hash
    枚举
      枚举是类
      code 与 desc 字段
      静态查找方法
      状态机流转
      EnumMap 与 EnumSet
    内部类
      成员内部类
      静态内部类
      局部内部类
      匿名内部类
      Lambda 简化对照
    反射与注解
      三种获取 Class
      反射创建对象
      调用私有方法
      自定义 MyDoc 注解
      注解读取
      性能代价
    动手练习 5 题
      接口加工厂
      equals 与 hashCode 去重
      枚举状态机
      反射打印字段
      匿名 Comparator
```

---

### 阶段 3　核心类库　`stage-03-corelib`

```mermaid
mindmap
  阶段3 核心类库
    String 深入
      不可变性的实现
      常量池与 intern
      编译期折叠
      循环拼接的平方级拷贝
      split 正则陷阱
      编码与乱码
    包装类与 BigDecimal
      装箱拆箱
      Integer 缓存
      null 拆箱 NPE
      浮点误差
      divide 必须指定精度
      RoundingMode
      金额分摊余数
    日期时间
      LocalDate 与 LocalDateTime
      Instant 与时间戳
      Duration 与 Period
      DateTimeFormatter
      时区与夏令时
      旧 Date 的三大问题
    集合
      List
        ArrayList 与 LinkedList
        remove 重载陷阱
        subList 是视图
        Arrays.asList 定长
        List.of 不可变
      Set
        HashSet 去重
        equals 与 hashCode 四种组合
        LinkedHashSet 保序
        TreeSet 排序
      Map
        getOrDefault
        computeIfAbsent
        merge
        LinkedHashMap 顺序
        TreeMap 区间查询
    HashMap 原理
      扰动函数
      桶定位 n-1 与 hash
      哈希碰撞
      0.75 扩容阈值
      16 到 32 搬迁
      树化规则
    迭代器
      手写迭代器
      for-each 反糖
      ConcurrentModificationException
      iterator remove
      removeIf
      fail-fast
    泛型
      泛型类与方法
      类型擦除证明
      PECS 通配符
      数组协变
      Class 令牌绕开 new T
    异常体系
      受检与非受检
      finally 吞异常
      try-with-resources
      suppressed 异常
      异常链与包装
      为什么禁用 printStackTrace
    IO
      File 操作
      字节流分块复制
      缓冲流读写中文
      转换流指定编码
      序列化与 serialVersionUID
      transient
    NIO
      Path 与 Files
      Files.walk
      目录递归删除
      Channel 与 Buffer
      flip 与 clear
      transferTo 零拷贝
    动手练习 6 题
      词频统计排序
      List 去重保序
      分组求和
      BigDecimal 分摊守恒
      统计 java 文件行数
      自定义异常与资源关闭
```

---

### 阶段 4　并发编程与 JVM　`stage-04-concurrency`

```mermaid
mindmap
  阶段4 并发与 JVM
    线程基础
      继承 Thread
      实现 Runnable
      Callable 与 FutureTask
      六种线程状态
      join 等待
      interrupt 与中断标志
      sleep 与 wait
    原子性与可见性
      count 加加竞态
      synchronized 修复
      volatile 可见性
      volatile 不保证原子性
      对象锁与类锁
    死锁
      交叉加锁复现
      ThreadMXBean 检测
      固定加锁顺序
      缩小锁粒度
      tryLock 超时
    显式锁
      lock 与 finally unlock
      可重入 holdCount
      tryLock 与 lockInterruptibly
      公平锁
      Condition 有界队列
    线程池
      七大参数
      提交顺序与拒绝策略
      AbortPolicy 异常
      自定义 ThreadFactory
      Executors 的 OOM 风险
      CPU 与 IO 密集估算
      shutdown 与 awaitTermination
    ThreadLocal
      线程独立副本
      线程池脏数据
      必须 remove
      弱 key 强 value 泄漏
      InheritableThreadLocal
    并发工具
      CountDownLatch
      CyclicBarrier 复用
      Semaphore 限流
      Atomic 与 LongAdder
      ConcurrentHashMap 原子操作
      CopyOnWriteArrayList
    异步编排
      supplyAsync 与 runAsync
      thenApply thenCompose thenCombine
      exceptionally 与 handle
      allOf 与 anyOf
      orTimeout
      自建线程池
    虚拟线程
      Thread.ofVirtual
      十万任务对比平台线程
      不要池化
      pinning 与 CPU 密集边界
    JVM 基础
      运行时内存区域
      StackOverflowError
      类加载器层级
      双亲委派
      GC 分代与收集器
      jps jstack jmap jstat
      Arthas
    动手练习 5 题
      两线程交替打印
      并发调用三接口汇总
      Semaphore 限三并发
      BlockingQueue 生产者消费者
      修复可见性 bug
```

---

### 阶段 5　现代 Java 特性　`stage-05-modernjava`

```mermaid
mindmap
  阶段5 现代Java
    Lambda
      自定义函数式接口
      四大内置接口
      Bi 与 Unary 变体
      四种方法引用
      构造器引用
      this 指向外层
      effectively final 变量捕获
    Stream
      四种创建方式
      中间操作
      终端操作
      惰性求值证明
      流不可复用
      Collectors 全家桶
      groupingBy 与 partitioningBy
      装箱开销
      并行流四类陷阱
    Optional
      of 与 ofNullable
      map 与 flatMap
      orElse 与 orElseGet
      ifPresentOrElse
      orElseThrow
      五条反模式
    Record
      自动生成的方法
      紧凑构造器校验
      防御性拷贝
      实现接口与多态
      做分组统计载体
    sealed 与模式匹配
      sealed interface permits
      instanceof 模式匹配
      记录解构
      when 守卫
      穷尽性检查
      嵌套解构遇 null
    文本块
      语法与缩进剥离
      转义与续行
      formatted 模板
      SQL 与 JSON 对比
      不解决注入问题
    动手练习 6 题
      词频 Top3
      TreeMap 分组均值
      sealed 面积计算
      Optional 改写嵌套 null
      flatMap 拍平
      方法引用改写
```

---

### 阶段 6　数据库与持久化　`stage-06-database`

```mermaid
mindmap
  阶段6 数据库
    表设计
      七张核心表
      主键与唯一索引
      复合索引
      逻辑删除
      DECIMAL 金额
      为什么不用物理外键
      索引选择理由
    SQL 练习
      条件与排序分页
      聚合与 having
      多表 join
      COUNT DISTINCT
      窗口函数取每组 TopN
      子查询
      EXPLAIN 主键命中
      最左前缀验证
      索引失效三连
      深分页问题
    JDBC
      DriverManager 连接
      PreparedStatement
      自增主键回填
      ResultSet 映射
      addBatch 批处理
      资源关闭顺序
    事务
      关闭自动提交
      转账扣款与入账
      异常回滚
      原子扣减条件更新
      Savepoint 局部回滚
    SQL 注入
      字符型注入
      数字型注入
      删表注入
      预编译阻断原理
      井号与美元符的边界
      ORDER BY 白名单
    迷你 ORM
      Table Column Id 注解
      反射读写字段
      拼装 SQL
      ResultSet 映射
      对照 MyBatis 原理
    动手练习
      品类 Top3
      城市买家数
      近七天订单金额
      未支付明细
      低库存商品
      实现分页查询
      给 MiniORM 加 delete
```

---

### 阶段 7　Web 与 HTTP　`stage-07-web`

```mermaid
mindmap
  阶段7 Web与HTTP
    内嵌 Tomcat
      创建 Tomcat 实例
      setPort 与 addWebapp
      注册 Servlet Filter Listener
      端口占用提示
      shutdown hook
      curl 示例清单
    Servlet
      init service destroy
      单例多线程
      请求级状态不能放成员变量
      doGet 输出 HTML
    REST 接口
      五个端点
      pathInfo 解析
      Jackson 解析请求体
      统一响应体
      400 404 201 状态码
      手写繁琐引出 Spring MVC
    Filter
      日志过滤器 traceId
      耗时统计
      CORS 预检
      OPTIONS 直接返回
      与拦截器的区别
    Listener
      ServletContextListener
      初始化假数据
      销毁清理
    JSON
      ObjectMapper 单例
      JavaTimeModule
      日期格式
      忽略未知字段
      统一 Result
    动手练习 3 题
      列表加分页
      创建加参数校验
      响应封装抽工具方法
```

---

### 阶段 8　Spring 全家桶　`stage-08-springboot`

```mermaid
mindmap
  阶段8 Spring全家桶
    启动与自动配置
      SpringBootApplication 三合一
      MapperScan
      EnableAsync 与 EnableScheduling
      自动配置加载流程
    IoC 与 DI
      三层职责 Controller Service Mapper
      构造器注入
      Bean 生命周期
      作用域
      循环依赖与三级缓存
    统一响应与异常
      Result
      ErrorCode
      BizException
      RestControllerAdvice
      参数校验异常处理
      兜底不外泄堆栈
    参数校验
      Valid 与 Jakarta 注解
      分组校验概念
      分页边界修正
    持久层
      MyBatis 注解 SQL
      数组形式动态 SQL
      Param 绑定
      useGeneratedKeys
      下划线转驼峰
    声明式事务
      rollbackFor
      readOnly
      传播行为
      五种事务失效场景
    拦截器与跨域
      WebMvcConfig 注册
      X-Token 校验
      CORS 配置
      OPTIONS 放行
      401 JSON
    AOP
      自定义 LogExecution
      Around 环绕通知
      方法名参数耗时
      JDK 代理与 CGLIB
      自调用失效
    事件 异步 定时
      UserCreatedEvent
      EventListener
      Async 发邮件
      Scheduled 心跳
    配置与数据
      application.yml
      H2 内存库与控制台
      schema 与 data 初始化
      MyBatis 日志
    MockMvc 测试
      分页用例
      创建用例
      校验失败用例
    动手任务 5 项
      分页排序参数
      年龄区间查询
      只记录慢请求
      H2 换 MySQL
      事务提交后发邮件
```

---

### 阶段 9　中间件与工程化　`stage-09-middleware`

```mermaid
mindmap
  阶段9 中间件与工程化
    认证链路
      SecurityFilterChain
      STATELESS 会话
      关闭 csrf
      放行登录接口
      JWT 过滤器位置
      401 与 403 两个出口
    JWT
      jjwt 012 新 API
      signWith 与 verifyWith
      parseSignedClaims
      密钥长度要求
      过期时间
      环境变量注入
    RBAC
      登录换 token
      PreAuthorize
      EnableMethodSecurity
      普通用户与管理员对照
    Redis 缓存
      缓存用户 JSON
      TTL 与空值缓存
      防穿透
      降级查库 db-fallback
      先更新库再删缓存
    分布式锁
      setIfAbsent 加过期
      Lua 校验并删除
      为什么校验 value
      并发扣库存只成功十次
    限流
      Redis 固定窗口
      超阈值返回 429
      降级本地计数
    测试
      MockMvc 无 token 401
      登录拿 token 访问
    部署
      docker compose 起 Redis
      AOF 持久化
      healthcheck
    动手任务 5 项
      验证码存 Redis
      限流改令牌桶
      缓存随机过期
      Redisson 替换手写锁
      缓存与库最终一致
```

---

### 阶段 10　微服务（任务清单）

```mermaid
mindmap
  阶段10 微服务
    前置条件
      单体项目能独立完成
      理解事务传播
      Docker Compose 起环境
      能解释缓存三大问题
    服务拆分
      DDD 限界上下文
      服务与数据库独立
      为什么不能跨服务 join
    注册与配置
      Nacos 或 Eureka
      配置中心
      下线感知时间
    服务调用
      OpenFeign
      LoadBalancer
      超时重试熔断
      重试与非幂等
    网关
      Spring Cloud Gateway
      统一路由
      鉴权下沉
      内部信任网关注入信息
    分布式事务
      本地消息表加消息队列
      2PC TCC Saga 对比
      最终一致性
    可观测性
      Micrometer Tracing
      Zipkin 或 SkyWalking
      traceId 定位慢请求
```

---

### 阶段 11　综合实战项目（任务清单）

```mermaid
mindmap
  阶段11 综合实战
    项目B 后台管理系统
      用户与角色
      菜单权限
      字典与操作日志
      统一响应与错误码
      分页排序搜索
      权限注解 403
      AOP 操作日志
      OpenAPI 文档
      单元测试与接口测试
    项目C 完整业务系统
      内容社区
      电商简化版
      在线考试
      缓存设计
      异步解耦
      定时任务
      文件上传
      JWT 与 RBAC
      Docker 部署
      压测报告
    交付物
      README 架构图
      表设计说明
      接口清单
      部署步骤
      docker compose
      sql 脚本
      分层代码与测试
```

---

### 阶段 12　进阶方向（长期）

```mermaid
mindmap
  阶段12 进阶方向
    源码深入
      Spring refresh 十二步
      三级缓存
      AOP 代理创建时机
      MyBatis 执行流程
      HashMap 与 ConcurrentHashMap
    性能与稳定性
      JVM 参数
      GC 日志
      jstack jmap jstat
      Arthas
      JMeter 压测
      瓶颈分析
    分布式纵深
      Redisson 看门狗
      分布式事务
      消息中间件原理
      分库分表
      读写分离
    云原生
      Docker
      Kubernetes
      Helm
      GraalVM 原生镜像
    其他生态
      Netty
      Kotlin
      Quarkus 与 Micronaut
      大数据 Flink Spark
      Android
```

---

## 四、横向主线：学习方法与前端迁移

```mermaid
mindmap
  横向主线
    单章学习流程
      读 README
      跑 Main 观察输出
      完成 TODO
      对照参考答案
      做自测题
      通过验收
    前端经验迁移
      npm 到 Maven
      Promise 到 CompletableFuture
      原型链到类继承
      三等号到 equals
      事件循环到多线程阻塞模型
      Express 到 Spring MVC
      axios 拦截器到 Spring 拦截器
    高频踩坑
      String 比较用 equals
      包装类缓存区间
      只有值传递
      Arrays asList 定长
      HashMap 的 key 契约
      遍历中删除用迭代器
      受检异常必须处理
      finally 不要 return
      金额用 BigDecimal
      日期用 java.time
      自调用导致事务失效
      Long 主键精度丢失
    验收标准
      阶段2 讲清 equals 契约与多态
      阶段3 画出 HashMap 结构
      阶段4 定位死锁与设线程池
      阶段6 用 EXPLAIN 证明走索引
      阶段8 从零搭 CRUD 全链路
      阶段9 落地 JWT RBAC 与分布式锁
    推荐资源
      Oracle Java Tutorials
      Spring Guides 与 Reference
      MyBatis 官网
      MySQL 手册
      Redis 文档
      Java 核心技术 卷 I
      Effective Java
      深入理解 Java 虚拟机
      MySQL 实战 45 讲
```

---

## 五、代码索引

| 阶段 | 模块目录 | 入口类（`java -cp <模块>/target/classes ...`） | 依赖 |
| --- | --- | --- | --- |
| 1 | `stage-01-basic` | `com.javastudy.stage01.Main` | 纯 JDK |
| 2 | `stage-02-oop` | `com.javastudy.stage02.Main` | 纯 JDK |
| 3 | `stage-03-corelib` | `com.javastudy.stage03.Main` | 纯 JDK |
| 4 | `stage-04-concurrency` | `com.javastudy.stage04.Main` | 纯 JDK |
| 5 | `stage-05-modernjava` | `com.javastudy.stage05.Main` | 纯 JDK |
| 6 | `stage-06-database` | `com.javastudy.stage06.Main` | JDBC 部分需 MySQL |
| 7 | `stage-07-web` | `com.javastudy.stage07.Main` | Tomcat、Jackson |
| 8 | `stage-08-springboot` | `com.javastudy.stage08.Stage08Application` | Spring Boot 3 + H2 |
| 9 | `stage-09-middleware` | `com.javastudy.stage09.Stage09Application` | Spring Boot 3 + Security + Redis |
| 10~12 | `stage-10-microservice`、`stage-11-project`、`stage-12-advanced` | 仅 README 任务清单 | — |

常用命令：

```bash
# 编译全部
mvn -q clean compile

# 运行纯 JDK 阶段
java -cp stage-03-corelib/target/classes com.javastudy.stage03.Main

# 运行 Spring Boot 阶段
mvn -q -pl stage-08-springboot spring-boot:run
cd stage-09-middleware && docker compose up -d && mvn -q spring-boot:run
```
