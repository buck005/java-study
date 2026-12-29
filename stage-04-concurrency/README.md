# 阶段 4：并发编程与 JVM 基础

> 面向有前端经验的学习者。本阶段是整个 Java 路线里**难度最高、也最容易被跳过**的一段：
> 前端那套「单线程 + 事件循环 + Promise」的经验在这里几乎全部失效，
> 但一旦建立「多线程 + 锁 + 内存模型」的心智模型，后面 Spring、连接池、Redis 客户端、Netty 都不再有黑盒。

## 一、学习目标

学完本阶段你应当能够：

1. 用三种方式创建线程，说清 NEW / RUNNABLE / BLOCKED / WAITING / TIMED_WAITING / TERMINATED 分别在什么场景出现。
2. 讲清线程安全三要素：**原子性、可见性、有序性**，并知道 `synchronized` / `volatile` / `Atomic*` 各自解决哪一个。
3. 写出一个会死锁的程序，并用 `jstack`（或 `ThreadMXBean`）定位；用「固定加锁顺序 / 减少锁粒度 / tryLock 超时」修掉它。
4. 说清 `ThreadPoolExecutor` 七大参数，能根据 CPU 密集 / IO 密集给出合理的线程数，并解释为什么禁止用 `Executors.newFixedThreadPool`。
5. 说清 `ThreadLocal` 的原理与内存泄漏原因，养成 `finally { remove(); }` 的习惯。
6. 会用 `CompletableFuture` 做链式编排与超时控制，并把它和 `Promise` 一一对上。
7. 会用 JDK 21 虚拟线程，说清它适合什么、不适合什么。
8. 画出 JVM 内存区域，说清类加载的双亲委派，知道 `jps / jstack / jmap / jstat` 各自用在哪一步。

### 先建立心智模型：JS 事件循环 vs Java 多线程

| 维度 | 前端（JS / 浏览器 / Node） | Java |
| --- | --- | --- |
| 执行模型 | 单线程 + 事件循环，宏任务 / 微任务排队 | 多线程真并行，每个 `new Thread().start()` 都是独立执行流 |
| 异步写法 | `Promise` / `async-await`，回调永不阻塞线程 | `CompletableFuture`（异步）或阻塞调用（JDBC、`InputStream.read`） |
| 并发安全 | 只有一条线程在跑，「共享状态」只需考虑交错顺序 | 真的同时读写同一块内存，可见性、原子性、有序性都会出问题 |
| 「等待」的代价 | `await` 只挂起当前协程，线程继续跑别的任务 | `Thread.sleep` / `synchronized` 阻塞的是整条线程，线程池会被耗尽 |
| 并发限流 | `Promise.all` + `p-limit` | `Semaphore` / 有界线程池 + 拒绝策略 |
| 并发容器 | 不可变数据、`immer` | `ConcurrentHashMap`、`CopyOnWriteArrayList`、`BlockingQueue` |
| 排查手段 | DevTools 的 Performance / Memory 面板 | `jps / jstack / jmap / jstat / arthas` |
| 最典型的坑 | 闭包持有 DOM 导致内存泄漏 | 忘记 `unlock()` / 忘记 `remove()` / 无界队列 OOM / 死锁 |

一句话总结：**前端的「并发」是排队，Java 的「并发」是并行。** 排队只需要关心顺序，并行必须关心内存。

## 二、文件导读

| 文件 | 讲什么 | 关键结论 | 大约耗时 |
| --- | --- | --- | --- |
| `Main.java` | 阶段入口，按步骤串起全部 Demo | 每步都有超时/上限，整体 10~15 秒跑完 | - |
| `basic/ThreadBasicsDemo.java` | 三种创建方式、生命周期 6 种状态、`join`、`interrupt`、`sleep` vs `wait` | `interrupt` 是协作式的；`InterruptedException` 抛出后标志会被清除，必须自己恢复 | 约 1.5s |
| `sync/SynchronizedVolatileDemo.java` | 竞态条件、`synchronized` 修复、`volatile` 可见性、`volatile` 不保证原子性、对象锁 vs 类锁 | `count++` 是「读-改-写」三步；`volatile` 只解决可见性；对象锁并行、类锁串行 | 约 1~3s |
| `sync/DeadlockDemo.java` | 复现死锁、`ThreadMXBean` 检测、固定加锁顺序 / 减少锁粒度 / `tryLock` 三种修复 | 死锁的本质是「等待环路」；死锁线程设为 daemon 才能让 JVM 正常退出 | 约 1s |
| `lock/ReentrantLockDemo.java` | `lock/unlock` 必须在 `finally`、可重入、`tryLock`、可中断锁、公平锁、`Condition` 有界队列 | 显示锁能力更强但必须自己释放；`Condition` 比 `wait/notifyAll` 更精确 | 约 1.5s |
| `pool/ThreadPoolDemo.java` | 七大参数、提交顺序、`AbortPolicy` 拒绝、`ThreadFactory` 命名、`shutdown` + `awaitTermination`、CPU/IO 参数建议 | 执行顺序是 core → queue → max → 拒绝策略；`Executors` 的工厂方法有 OOM 风险 | 约 0.5s |
| `tool/ThreadLocalDemo.java` | 线程副本、线程池不 `remove` 导致脏数据、内存泄漏原理、`InheritableThreadLocal` | 在线程池里必须 `finally { remove(); }`；泄漏根因是弱引用 key + 强引用 value | 约 0.2s |
| `tool/ConcurrentToolsDemo.java` | `CountDownLatch`、`CyclicBarrier`（可复用）、`Semaphore` 限流、`AtomicInteger` vs `LongAdder`、`computeIfAbsent`、`CopyOnWriteArrayList` | Latch 一次性、Barrier 可复用；`LongAdder` 写竞争更小；COW 迭代器是旧快照 | 约 1.5s |
| `future/CompletableFutureDemo.java` | `supplyAsync/runAsync`、`thenApply/thenCompose/thenCombine`、`exceptionally/handle`、`allOf/anyOf`、`orTimeout` | 必须自己传线程池；回调可能跑在任意线程；`allOf` 耗时约等于最慢的那个任务 | 约 1s |
| `virtual/VirtualThreadDemo.java` | `Thread.ofVirtual()`、10 万虚拟线程 vs 200 平台线程、虚拟线程执行器、适用边界 | 虚拟线程把线程变便宜，专治「大量阻塞 IO」；CPU 密集与 `synchronized` 长阻塞要小心 | 约 2~4s |
| `jvm/JvmBasicsDemo.java` | `Runtime` / `MemoryMXBean` 内存概览、`StackOverflowError`、堆 OOM 参数说明、类加载器层级与双亲委派、GC 与排查命令 | 栈是线程私有的，`-Xss` 决定深度；`String.class.getClassLoader()` 是 `null` | 约 0.3s |
| `practice/Stage04Practice.java` | 5 个动手任务（TODO）+ 文件末尾参考答案 | `Main` 里跑的是参考答案；自己写的时候留意超时与终止条件 | 约 2s |

## 三、运行方式

环境要求：**JDK 21+**（虚拟线程与 `Thread.ofVirtual()` 需要 21）。

### 方式一：Maven

```bash
# 在工程根目录
mvn -q -pl stage-04-concurrency -am clean compile
java -cp stage-04-concurrency/target/classes com.javastudy.stage04.Main
```

### 方式二：只用 JDK（不装 Maven 也能跑）

```bash
cd stage-04-concurrency
mkdir -p out
javac -encoding UTF-8 -d out $(find src/main/java -name "*.java")
java -cp out com.javastudy.stage04.Main
```

### 单独运行某一个 Demo

每个 Demo 类都有 `public static void run()`，但最省事的做法是把它在 `Main` 里的那一行注释掉：
先整段跑一遍看整体效果，再逐个「只留一个」精读。

### 各步骤耗时参考

| 步骤 | 内容 | 耗时 |
| --- | --- | --- |
| 1 | 线程基础 | 约 1.5s |
| 2 | 线程安全（含可见性循环） | 约 1~3s |
| 3 | 死锁 | 约 1s |
| 4 | ReentrantLock / Condition | 约 1.5s |
| 5 | 线程池 | 约 0.5s |
| 6 | ThreadLocal | 约 0.2s |
| 7 | 并发工具 | 约 1.5s |
| 8 | CompletableFuture | 约 1s |
| 9 | 虚拟线程 | 约 2~4s |
| 10 | JVM 基础 | 约 0.3s |
| 11 | 练习参考答案 | 约 2s |

整体 **10~15 秒**。所有示例都有超时或次数上限，正常情况一定跑完并退出；
如果卡住超过 30 秒，说明你改动过的代码把某个 `await` / `join` 的兜底逻辑删掉了。

## 四、动手任务

先做 `practice/Stage04Practice.java` 里的 5 个 TODO，再对照文件末尾的「参考答案」。

1. **两个线程交替打印 1~100**：`odd-printer` 打奇数、`even-printer` 打偶数，输出必须是严格交替的 `1,2,3,...,100`。
   提示：`synchronized` + `wait/notifyAll`，或两个 `Semaphore` 互传许可。
2. **线程池 + `CompletableFuture` 并发调用 3 个模拟接口并汇总**：三个接口分别 120ms / 150ms / 100ms，
   总耗时应该接近 150ms（而不是 370ms），并且必须带超时。
3. **`Semaphore` 实现最多 3 个并发的下载器**：提交 8 个任务，打印过程中观测到的最大并发数（应当是 3）。
4. **`BlockingQueue` 实现生产者-消费者**：队列容量 3，生产 8 条消息后放结束标记，消费者取到标记退出。
5. **修复一段有可见性 bug 的代码**：`while (running) { count++; }` 配 `running = false;`，
   修好之后 worker 应该「很快退出」，而不是跑满次数上限。

进阶（不强制，但强烈建议动手）：

6. 给 `ThreadPoolDemo` 换成 `CallerRunsPolicy`，观察「谁提交谁执行」的现象，并解释为什么它能起到限流作用。
7. 把 `DeadlockDemo` 的死锁线程改成非 daemon，用 `jstack <pid>` 亲眼看看 `Found one Java-level deadlock` 的输出。
8. 用 `Executors.newVirtualThreadPerTaskExecutor()` 把 `practice` 的任务 3 改写成虚拟线程版本，对比耗时与并发上限。

## 五、自测题

<details>
<summary>1. 为什么 8 个线程各执行 5 万次 count++ 之后，结果小于 40 万？</summary>

因为 `count++` 不是原子操作，它被编译成「读 count → 加一 → 写回」三条指令。
两条线程可能读到同一个旧值（比如 100），各自加一后都写回 101，
其中一次更新就被覆盖了。丢失的次数取决于线程调度，每次运行都不一样。

修复方式三选一：`synchronized`、`ReentrantLock`、`AtomicInteger`（本质是 CAS 自旋）。
</details>

<details>
<summary>2. volatile 能保证原子性吗？它到底保证了什么？</summary>

不能。`volatile` 只保证两件事：
1）**可见性**：写操作立刻刷到主内存，读操作每次都从主内存读，别的线程能马上看到；
2）**禁止指令重排**（通过内存屏障），典型用途是双重检查锁单例里的 `instance` 字段。

`volatile int count; count++;` 仍然是三步操作，中间可能被插队，结果依然会丢更新。
它适合「一个线程写、多个线程读」的状态标志（如 `running`、`initialized`）。
</details>

<details>
<summary>3. sleep 和 wait 有什么区别？</summary>

- `Thread.sleep(ms)`：`Thread` 的静态方法；**不释放已持有的锁**；到点自动醒，状态是 `TIMED_WAITING`。
- `Object.wait()`：`Object` 的实例方法；**必须在 `synchronized` 块内调用**（否则 `IllegalMonitorStateException`）；
  **会释放对象锁**；需要别人 `notify/notifyAll` 或超时才醒，状态是 `WAITING` 或 `TIMED_WAITING`。

`wait` 必须写在 `while` 循环里判断条件，因为存在虚假唤醒，且被唤醒不代表条件成立。
</details>

<details>
<summary>4. 死锁的四个必要条件是什么？工程上有哪些可行的解法？</summary>

必要条件：互斥、持有并等待、不可剥夺、循环等待。

工程解法（对应打破后面三个条件）：
1）**固定加锁顺序**：所有线程按同一全局顺序（如账户 ID 升序）加锁，循环等待不可能形成；
2）**减少锁粒度 / 避免嵌套锁**：不要在一把锁里再去拿另一把锁，必要时拆成多次独立的原子操作；
3）**`tryLock(timeout)`**：拿不到就放弃并回滚，避免无限等待；
4）定位手段：`jstack <pid>` 看 `Found one Java-level deadlock`，或代码里用 `ThreadMXBean.findDeadlockedThreads()`。
</details>

<details>
<summary>5. 线程池的 corePoolSize、队列、maximumPoolSize 是怎样的配合关系？为什么禁止用 Executors.newFixedThreadPool？</summary>

提交顺序是：**核心线程未满 → 建核心线程；核心满了 → 进队列；队列满了 → 扩到 maximumPoolSize；还满 → 拒绝策略**。

注意「队列优先于扩容」这个反直觉的点：如果队列很大，`maximumPoolSize` 几乎永远用不上。

`Executors.newFixedThreadPool` / `newSingleThreadExecutor` 用的是 `LinkedBlockingQueue`（容量 `Integer.MAX_VALUE`），
任务堆积时队列无限增长直到 `OutOfMemoryError: Java heap space`；
`newCachedThreadPool` 的 `maximumPoolSize` 是 `Integer.MAX_VALUE`，可能创建海量线程直到
`OutOfMemoryError: unable to create native thread`。
正确做法：`new ThreadPoolExecutor(...)` 显式指定**有界队列** + 明确的**拒绝策略** + **命名的 ThreadFactory**。
</details>

<details>
<summary>6. 线程池里用 ThreadLocal 为什么会串数据？为什么会内存泄漏？</summary>

串数据：线程池的线程是复用的。`ThreadLocal` 的值挂在线程对象的 `ThreadLocalMap` 上，
线程不销毁，值就不会消失；下一个任务复用同一条线程时会读到上一个任务留下的值。

内存泄漏：`ThreadLocalMap` 的 `Entry` 继承 `WeakReference`，**key 是弱引用，value 是强引用**。
外部强引用消失后 key 会被回收变成 `null`，但 value 仍被 Entry 强引用，Entry 又被线程强引用，
于是 value 永远回收不掉。JDK 只会在 `get/set/remove` 时顺带清理 key 为 `null` 的 Entry，不访问就不清理。

结论：线程池里必须 `try { set(x); ... } finally { remove(); }`。
</details>

<details>
<summary>7. CompletableFuture 的 thenApply 和 thenCompose 有什么区别？和 Promise 怎么对应？</summary>

- `thenApply(fn)`：`fn` 返回的是普通值，结果类型是 `CompletableFuture<R>`，相当于 `Promise.then(v => ...)`。
- `thenCompose(fn)`：`fn` 返回的是另一个 `CompletableFuture`，用于**串行依赖**的两个异步调用，
  相当于 `async` 函数里 `await` 了两层。

如果该用 `thenCompose` 却用了 `thenApply`，会得到 `CompletableFuture<CompletableFuture<T>>`，
也就是「忘了 await」，最终 join 出来的是个 future 对象而不是结果。

其他对应：`allOf` ≈ `Promise.all`（但只返回 `Void`，要自己 `join` 各个结果）；
`anyOf` ≈ `Promise.race`；`exceptionally/handle` ≈ `catch`；
`orTimeout` 是前端没有原生对应物的超时控制。
</details>

<details>
<summary>8. 虚拟线程适合什么场景？为什么不能解决 CPU 密集问题？</summary>

适合：**大量线程在等待 IO**——HTTP 调用、数据库查询、消息队列拉取。
虚拟线程的栈放在堆上（KB 级），在 `sleep`、IO 等等待点会「卸载」载体线程，
所以十万、百万级并发也不会像平台线程那样把内存和线程数撑爆。

不适合 CPU 密集：算力只有那么多核，开十万条虚拟线程也只是在排队，
反而增加调度开销，CPU 密集场景应该用「核数 + 1」左右大小的平台线程池。

另外两个坑：
1）JDK 21 中在 `synchronized` 块内长时间阻塞会「钉住（pin）」载体线程，建议改用 `ReentrantLock`；
2）不要池化虚拟线程（固定大小的池等于退化成平台线程池），用 `newVirtualThreadPerTaskExecutor()` 即可。
</details>

## 六、验收标准

- [ ] 能不看代码写出「两个线程交替打印 1~100」并且不会死锁。
- [ ] 能解释 `count++` 为什么会丢更新，并给出三种修复方式。
- [ ] 能手写一个死锁示例，并用 `jstack` 或 `ThreadMXBean` 把死锁线程栈打印出来。
- [ ] 能说出 `ThreadPoolExecutor` 七个参数，并针对「CPU 密集」和「IO 密集」各给一组参数及理由。
- [ ] 能解释 `ThreadLocal` 内存泄漏的完整链路（Thread → ThreadLocalMap → Entry → 弱 key / 强 value）。
- [ ] 能用 `CompletableFuture` 把三个串行调用改写成并行编排，并加上整体超时。
- [ ] 能跑通 `VirtualThreadDemo` 并解释虚拟线程为什么能创建十万条。
- [ ] 能画出 JVM 内存区域图，说清双亲委派的作用与一个打破它的场景。
- [ ] `Stage04Practice` 的 5 个 TODO 全部完成，且 `Main` 与 `Stage04Practice.main` 都能正常退出（不卡死）。

## 七、常见坑清单

1. **`interrupt()` 不是强杀线程**：它只是设置中断标志；`InterruptedException` 抛出后标志会被清除，必须自己 `Thread.currentThread().interrupt()` 恢复。
2. **`unlock()` 不写在 `finally`**：临界区一抛异常，锁就永久泄漏，后续线程全部卡死。
3. **用 `volatile` 修 `count++`**：只修好了可见性，原子性仍然缺失，结果照样错。
4. **`synchronized` 锁错对象**：锁 `String` 常量、锁自动装箱的 `Integer`、锁会变的引用，等于没锁。
5. **`wait()` 不用 `while` 包住**：虚假唤醒会让条件判断失效。
6. **`ThreadLocal` 不 `remove`**：线程池复用线程导致串数据 + 内存泄漏（`ThreadLocal` 的值可能是大对象或用户信息）。
7. **用 `Executors.newFixedThreadPool`**：无界队列，流量一高就 OOM；必须自己 `new ThreadPoolExecutor` 并给有界队列。
8. **线程池不 `shutdown`**：非 daemon 线程会让 JVM 无法退出（`main` 结束了进程还在）。
9. **`CompletableFuture` 不传 Executor**：默认用公共 `ForkJoinPool.commonPool()`，阻塞任务会拖垮整个 JVM。
10. **异步调用不设超时**：一次下游卡住就把线程池占满，最终雪崩；`orTimeout` 是最便宜的保险。
11. **在 `synchronized` 里做远程调用 / 睡大觉**：锁持有时间越长，吞吐越低，还可能把连接池拖死。
12. **`forEach` 里改集合**：`ArrayList` 会抛 `ConcurrentModificationException`，并发场景请换并发容器。
13. **用 `System.currentTimeMillis()` 测耗时**：会受系统时间调整影响，统一用 `System.nanoTime()`。
14. **相信 `System.gc()`**：它只是建议，JVM 可以忽略；而且频繁 Full GC 会把服务停顿放大。
15. **把虚拟线程当银弹**：CPU 密集、`synchronized` 长阻塞、每条线程持有大 `ThreadLocal`，这几种场景虚拟线程救不了你。
