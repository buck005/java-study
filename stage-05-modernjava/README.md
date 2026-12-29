# 阶段 5：现代 Java 特性（JDK 8 → 21）

> 面向「有前端经验、会一点 SQL」的读者。本阶段全部是纯 JDK 代码，**没有任何第三方依赖**，`javac` 或 Maven 都能直接跑。

## 学习目标

学完这一节，你应该能：

1. 说清 Lambda 的本质：它是「只有一个抽象方法的接口」的实例，不是函数类型；理解 `this` 指向与变量捕获规则。
2. 熟练使用 `Function / Consumer / Supplier / Predicate` 及方法引用，把「循环 + if」改写成 Stream 链。
3. 分清 Stream 的中间操作与终端操作，知道**惰性求值**、**流不可复用**、**并行流的适用边界**。
4. 用 `Optional` 表达「方法可能查不到」，并避开 `isPresent() + get()`、`Optional` 当字段/参数这些反模式。
5. 用 `record` 替代纯数据 DTO，会用紧凑构造器做校验与防御性拷贝。
6. 用 `sealed interface` + `record` + `switch` 模式匹配写「封闭且穷尽」的分支逻辑。
7. 用文本块写多行 SQL / JSON，知道缩进剥离规则与 `\s`、续行的用法。

## 文件导读

| 文件 | 对应知识点 | 核心观察点 |
| --- | --- | --- |
| `src/main/java/com/javastudy/stage05/Main.java` | 阶段入口 | 按 `===== 步骤 N =====` 顺序跑完全部示例，最后打印小结 |
| `lambda/LambdaDemo.java` | 函数式接口、四大内置接口、方法引用、`this`、变量捕获 | 自定义接口 + 默认方法/静态方法；Lambda 里 `this` 指向外层；`int copy = i` 才能被闭包捕获 |
| `stream/StreamDemo.java` | 创建流、中间/终端操作、Collectors、惰性、并行流 | 不写终端操作时一行日志都没有；第二次使用同一个流抛 `IllegalStateException`；`Stream<Integer>` 与 `IntStream` 的耗时差 |
| `optional/OptionalDemo.java` | `of/ofNullable/empty`、`map/flatMap`、`orElse/orElseGet/orElseThrow`、反模式 | `orElse(expensive())` 即使有值也会执行兜底方法，`orElseGet` 不会 |
| `record/RecordDemo.java` | record 定义、紧凑构造器、实现接口、与 DTO 对比、可变组件 | `point.x()` 不是 `getX()`；`List.copyOf` 防御性拷贝；record 不适合需要 setter 的实体 |
| `modern/PatternMatchingDemo.java` | `sealed` + `permits`、record 解构、`when` 守卫、穷尽性、`instanceof` 模式匹配 | `area(Shape)` 没有 `default`；`case null` 才能处理 null；新增子类型时编译失败 |
| `modern/TextBlockDemo.java` | 文本块语法、缩进规则、`\s`、续行、`formatted` | 结束分隔符的位置决定剥离多少缩进；SQL 用文本块写但参数仍要 `?` |
| `practice/Stage05Practice.java` | 6 个动手任务 + 参考答案 | TODO 区方法体是空的，文件末尾是参考答案 |
| `pom.xml` | 模块定义 | 无任何 `dependencies`，纯 JDK |

## 运行方式

### 方式一：Maven（在模块目录内执行）

```bash
cd stage-05-modernjava
mvn -q clean compile
java -cp target/classes com.javastudy.stage05.Main
```

> 等其它阶段的模块都建好之后，也可以在工程根目录用 `mvn -q -pl stage-05-modernjava compile`。
> 现在先进入模块目录执行，避免根 `pom.xml` 里尚未创建的模块影响构建。

### 方式二：只用 JDK（不装 Maven 也能跑）

```bash
cd stage-05-modernjava
find src/main/java -name "*.java" > sources.txt
javac -encoding UTF-8 -d out @sources.txt
java -cp out com.javastudy.stage05.Main
```

> 需要 JDK 21+。`switch` 模式匹配、record 解构、`case null` 都在 21 正式，JDK 17 会编译失败。

## 动手任务

按顺序做，做完一个再跑一次 `Main` 对照输出：

1. **把 TODO 区跑通**：打开 `practice/Stage05Practice.java`，把 6 个 TODO 方法实现掉（先别看文件末尾的参考答案）。
2. **验证惰性**：在 `StreamDemo.lazyEvaluation()` 里删掉 `forEach` 这一行，观察控制台是否还会打印 `filter 执行了`。
3. **验证 orElse 的坑**：把 `OptionalDemo` 里 `orElseGet` 改回 `orElse`，看兜底方法被调用了几次。
4. **给 sealed 加一个分支**：给 `PatternMatchingDemo.Shape` 加一个 `record Pentagon(double side) implements Shape`，然后重新编译，观察 `area(Shape)` 报什么错——这就是「用编译器代替测试」。
5. **改写老代码**：随便找一段你自己写过的「for + if + 临时变量」的前端/Java 代码，用 Stream 重写一遍，并写下「可读性变好还是变差」的判断。
6. **文本块实战**：用文本块写一份 `docker-compose.yml` 或一条多表 `JOIN` 的 SQL，对比用 `+` 拼接时的可读性差异。

## 自测题

<details>
<summary>1. Lambda 的本质是什么？为什么 Java 需要「函数式接口」这个概念？</summary>

JVM 的类型系统里只有类与接口，没有函数类型。所以「把函数当参数传」只能落成「传一个实现了某接口的对象」。函数式接口就是那个接口，它只有一个抽象方法，编译器据此把 `(a, b) -> a + b` 推断成它的实现（底层走 `invokedynamic`，不在编译期生成 `Xxx$1.class`）。

对照 TS：`type F = (a: number) => number` 只是编译期类型，运行时不存在；Java 的函数式接口是真实类型，可以被反射、可以 new 匿名类。
</details>

<details>
<summary>2. Lambda 里的 this 指向谁？和匿名内部类有什么不同？</summary>

Lambda 没有自己的 `this`，它指向**定义 Lambda 的外层实例**；匿名内部类的 `this` 指向**匿名类对象本身**。所以匿名类里能访问自己的字段，Lambda 里访问到的是外层字段。其余差异：Lambda 不生成独立 class 文件、只能对应一个抽象方法；匿名类可以重写多个方法、可以有自己的字段。
</details>

<details>
<summary>3. 为什么 Lambda 捕获的局部变量必须是 effectively final？</summary>

Lambda 可能比当前方法活得更久（存进集合、交给别的线程执行）。如果允许后续修改，执行时读到的是哪个时刻的值就无法确定。Java 选择直接禁止；这也是它规避 JS 里 `var` 闭包坑的方式。注意「effectively final」不等于写了 `final` 关键字，只要赋值一次后不再变，编译器就认可。
</details>

<details>
<summary>4. Stream 的惰性求值体现在哪里？</summary>

中间操作（`filter/map/sorted/...`）只构建「配方」，不执行；必须遇到终端操作（`forEach/collect/count/reduce/anyMatch/findFirst`）才真正遍历。好处是只遍历一次、能短路（`findFirst` 命中即停）；坑是在中间操作里写日志/计数，不调用终端操作就什么都不会发生。
</details>

<details>
<summary>5. 为什么流不能复用？</summary>

`Stream` 的设计是「一次性管道」：它可能来自 IO、可能已被并行切分、可能已关闭，复用语义无法统一，所以第二次使用直接抛 `IllegalStateException`。需要多次遍历就重新 `list.stream()`，或先 `collect` 成集合。
</details>

<details>
<summary>6. orElse 与 orElseGet 的区别？</summary>

`orElse(T)` 的参数是**值**，方法调用前一定先算好——`Optional.of("x").orElse(expensive())` 也会执行 `expensive()`。`orElseGet(Supplier)` 的参数是**函数**，只有 Optional 为空时才调用。兜底逻辑昂贵（查库、建对象）时必须用 `orElseGet`。需要「空就报错」时用 `orElseThrow`，把空转成明确业务异常。
</details>

<details>
<summary>7. 并行流为什么慎用？</summary>

它用公共 `ForkJoinPool`，且只在「数据量大 + 每个元素计算重 + 无状态 + 无副作用 + 底层易切分（数组/ArrayList/IntStream）」时才划算。小数据反而更慢；往普通 `ArrayList` 里 `add` 会漏数据甚至越界；IO 阻塞会拖垮整个 JVM 的并行任务。另外 `forEach` 在并行下不保证顺序，需要顺序得用 `forEachOrdered`。
</details>

<details>
<summary>8. sealed + record + switch 模式匹配解决了什么问题？</summary>

`sealed` 把「谁能实现我」写进类型系统，编译器因此能做**穷尽性检查**：`switch` 不写 `default` 也要求覆盖所有子类型；以后新增一个 `Pentagon`，所有相关 `switch` 立刻编译失败，逼你补齐逻辑。同时 record 解构让你一个 `case` 就拿到类型与字段，省掉强制转换。注意：模式匹配遇到 `null` 会抛 NPE，要处理就显式写 `case null`。
</details>

## 验收标准

- [ ] 能不看资料说出 Lambda 与匿名内部类的三点差异，并解释变量捕获规则。
- [ ] 能把一段 `for + if + 累加` 改写成 Stream，并说清中间操作与终端操作分别是什么。
- [ ] 能解释为什么 `orElse` 可能白跑一次，并给出 `orElseGet` 的写法。
- [ ] 能写出一个带校验的 `record`，并说明 record 不适合什么场景（可变实体、需要 setter/无参构造的框架实体）。
- [ ] 能写出 `sealed interface + 3 个 record + 无 default 的 switch`，并解释穷尽性检查的价值。
- [ ] `Main` 全流程无异常跑完，且 `practice/Stage05Practice` 的 6 个 TODO 你自己实现过一遍。

完成后进入 [阶段 6：数据库与持久化](../stage-06-database/README.md)。
