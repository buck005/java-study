# 阶段 2：面向对象（重点）

> 面向「有前端经验、第一次认真写 Java」的读者。JS 也有 `class`，但那是原型链的语法糖；Java 的类是真正的一等结构：字段在编译期确定、方法是静态分派/动态绑定、接口可以有默认实现。
> 全部代码只用 JDK 21 标准库，不引入任何第三方依赖。

## 学习目标

1. 能写出一个合格的 JavaBean：字段 `private`、构造器校验、getter/setter 带业务规则、重写 `toString`。
2. 能解释继承、重写、`super`、抽象类与模板方法，知道 Java 是单继承 + 多实现。
3. 能设计「接口 + 多实现 + 工厂」的结构，并说清它为什么比一长串 `if-else` 更好维护。
4. 能正确重写 `equals` 与 `hashCode`，解释只重写其一的后果，并避开 `Integer` 缓存陷阱。
5. 会用枚举承载业务码与状态机，会选 `EnumMap` / `EnumSet`；能分辨四种内部类。
6. 能用反射创建对象、调用私有方法、读取自定义注解，并说明框架为何依赖它、代价是什么。

## 文件导读

阅读顺序按下表从上到下，`Main` 会按同样的顺序把 7 个 Demo + 1 份参考答案跑一遍。

| 文件 | 讲什么 | 阅读顺序 |
| --- | --- | --- |
| `pom.xml` | 模块坐标，父工程统一管 Java 21 与编码，本模块零依赖 | 0 |
| `src/main/java/com/javastudy/stage02/Main.java` | 阶段唯一入口，8 个步骤串完整个阶段 | 1（先跑起来） |
| `account/Account.java` | 封装：`private` 字段、`final` 语义、构造器校验、`deposit/withdraw` 行为方法、`toString` | 2 |
| `account/EncapsulationDemo.java` | 构造器校验、存取款校验、`IllegalArgumentException` 与 `IllegalStateException` 的分工 | 3 |
| `inheritance/Animal.java` | `abstract` 类、抽象方法、模板方法 `dailyRoutine()`、`protected` 的用途 | 4 |
| `inheritance/Dog.java` | `extends`、`super(...)` 必须在第一行、`@Override` 的价值、`super.describe()` 复用 | 5 |
| `inheritance/Cat.java` | 第二个子类，观察「同一模板、不同实现」 | 6 |
| `inheritance/InheritanceDemo.java` | 多态数组遍历、向上转型、`instanceof` + 向下转型、`ClassCastException` | 7 |
| `polymorphism/Payment.java` | 接口三件套：抽象方法、`default` 方法、`static` 方法；嵌套 `record` 作返回值 | 8 |
| `polymorphism/AlipayPayment.java` | 一个实现：参数校验 + 返回结果对象 + 重写 `default` 方法 | 9 |
| `polymorphism/WechatPayment.java` | 另一个实现：重写 `supportRefund()` 体现「默认值 + 个别覆盖」 | 10 |
| `polymorphism/PaymentFactory.java` | 静态注册表工厂、`static` 初始化块、工具类的 `private` 构造器 | 11 |
| `polymorphism/PolymorphismDemo.java` | `if-else` 之痛、工厂 + 策略、`static` 接口方法调用规则、运行时新增实现 | 12 |
| `objectmethod/EqualsHashCodeDemo.java` | `==` vs `equals`、只重写 `equals` 的后果、`HashSet`/`HashMap` 去重、`Integer` 缓存 -128~127 | 13 |
| `enums/OrderStatus.java` | 枚举带字段与方法、`ofCode` 查找、用 `switch` 表达式写状态机 | 14 |
| `enums/EnumDemo.java` | `values/valueOf/name/ordinal`、枚举 `switch`、`EnumMap`、`EnumSet` | 15 |
| `innerclass/InnerClassDemo.java` | 成员/静态/局部/匿名内部类，以及 Lambda 如何简化匿名类 | 16 |
| `reflect/MyDoc.java` | 自定义注解：`@Retention(RUNTIME)`、`@Target`、注解属性与默认值 | 17 |
| `reflect/ReflectionDemo.java` | 获取 `Class`、反射建对象、`setAccessible` 调私有方法、读注解、性能对比 | 18 |
| `practice/Stage02Practice.java` | 5 个 TODO 任务 + 参考答案（`Answers` 内部类） | 19（动手） |
| `README.md` | 本文件 | 随时回看 |

### 术语速查（第一次出现时都解释过，这里汇总）

- **封装（encapsulation）**：把数据藏起来，只暴露受控的操作入口。JS 用 `#private` 或闭包模拟，Java 用访问修饰符 + 编译期检查。
- **访问修饰符**：`private`（只有本类）、`default`（同包，不写就是它）、`protected`（同包 + 子类）、`public`（全局）。
- **重写（override）**：子类重新实现父类方法，签名必须一致；`@Override` 让编译器帮你校验。
- **重载（overload）**：同一个类里方法名相同、参数列表不同，编译期决定调哪个。
- **多态（polymorphism）**：父类/接口类型的变量指向子类对象，调用方法时按「对象的真实类型」执行（动态绑定/动态分派）。
- **抽象类（abstract class）**：不能实例化，可以既有抽象方法（子类必须实现）又有具体方法（复用代码）。
- **接口（interface）**：一组能力契约。Java 接口可以有 `default`/`static` 方法体，但**不能有实例字段**（只能有 `public static final` 常量）。
- **函数式接口**：只有一个抽象方法的接口（如 `Comparator`、`Runnable`），因此可以用 Lambda 实现。
- **反射（reflection）**：运行时通过 `Class` 对象检查并操作类（建对象、调方法、读写字段、读注解）。
- **注解（annotation）**：贴在代码上的元数据，本身不执行逻辑，需要反射去读它才有意义。

## 运行方式

### 方式一：Maven（推荐，在工程根目录）

```bash
# 只编译本模块（父 pom 已声明 modules）
mvn -q -pl stage-02-oop -am compile

# 运行入口类
java -cp stage-02-oop/target/classes com.javastudy.stage02.Main
```

### 方式二：只用 JDK

```bash
cd stage-02-oop
find src/main/java -name "*.java" > sources.txt
javac -encoding UTF-8 -d out @sources.txt
java -cp out com.javastudy.stage02.Main
```

> 反射示例依赖「嵌套类的二进制名」，用 `javac` 编译和用 Maven 编译结果一致，不需要额外参数。

## 动手任务

打开 `src/main/java/com/javastudy/stage02/practice/Stage02Practice.java`，先写 TODO，再对照 `Answers`。

| 任务 | 要求 | 提示关键词 |
| --- | --- | --- |
| 任务 1 | 设计 `Notifier` 接口 + 两个实现 + 工厂 | `default` 方法、`Map<String, Notifier>`、未知渠道抛异常 |
| 任务 2 | 让对象在 `HashSet` 里去重 | 先只重写 `equals` 观察 `size()==2`，再补 `Objects.hash` |
| 任务 3 | 用枚举实现状态机 | 复用 `OrderStatus.canTransitTo`、双重循环、想想 `if-else` 版本要改几处 |
| 任务 4 | 用反射打印任意对象的字段名与值 | `getDeclaredFields`、`setAccessible(true)`、`static` 字段传 `null` |
| 任务 5 | 用匿名内部类实现 `Comparator` | 先按长度、再按字典序；写完后用 Lambda 再写一遍对比 |

验收方式：`Main` 的「步骤 8」会打印参考答案输出，用同样输入跑你自己的 TODO 版本，结果一致即可。

## 自测题

1. 为什么 `Account` 的 `balance` 字段要用 `private`？如果写成 `public` 会有什么具体问题？
2. `equals` 与 `hashCode` 的契约是什么？只重写 `equals` 时，`HashSet` 会出现什么现象，为什么？
3. `Integer a = 127; Integer b = 127;` 与 `Integer c = 128; Integer d = 128;`，两组 `a == b`、`c == d` 的结果分别是什么？为什么？
4. Java 接口和 TS 的 `interface` 有什么本质区别？`default` 方法解决了什么问题？
5. 抽象类和接口怎么选？什么情况下必须用抽象类？
6. `new Dog(...)` 里 `super(name)` 为什么必须写在第一行？不写会怎样？
7. 为什么框架（Spring / MyBatis / JUnit）离不开反射？反射的代价有哪些？
8. 枚举里 `ordinal()` 为什么不适合存数据库？应该存什么？

<details>
<summary>参考答案（先自己回答，再展开）</summary>

1. 因为「余额不能为负」这条业务规则只有在字段被完全控制时才成立。`private` + 构造器/`deposit`/`withdraw`/`setBalance` 全都校验，外部就没有绕过校验的路径；若字段是 `public`，任何代码都能写 `account.balance = -999`，对象状态被破坏，后面所有依赖余额的方法都要额外防御，bug 会散落各处。
2. 契约：`equals` 返回 `true` 的两个对象，`hashCode` 必须相等；`hashCode` 相等时 `equals` 不一定相等（哈希冲突是允许的）。只重写 `equals` 时，`HashSet` 会先用默认 `hashCode`（基于内存地址）找桶，两个「内容相同」的对象落在不同桶里，根本不会执行 `equals`，于是去重失败（`size()` 是 2）、`contains` 返回 `false`、`remove` 也删不掉。
3. `a == b` 是 `true`，`c == d` 是 `false`。`Integer.valueOf`（自动装箱走的就是它）对 -128~127 返回缓存中的同一个对象，超出范围每次新建对象。所以包装类一律用 `equals` 比较，或者先拆箱。
4. 本质区别：Java 接口可以有**方法体**（`default` / `static` 方法），但不能有**实例字段**（只能有 `public static final` 常量），并且一个类可以实现多个接口；TS 的 `interface` 只有类型声明，编译后完全消失，不参与运行时。`default` 方法解决的问题是：给已发布的接口新增方法时，不破坏所有已有实现类（JDK 8 给 `Collection` 加 `stream()` 就是靠它）。
5. 选接口：只需要定义「能做什么」，实现之间没有共享代码，且希望一个类能同时具备多种能力（多实现）。选抽象类：需要**共享字段和已实现的方法**（模板方法、公共状态），并且希望限制「只能是这个家族的子类」。一句话：抽象类复用代码，接口定义能力。
6. 因为子类构造器执行前，父类的字段必须先完成初始化（否则子类可能用到未初始化的父类状态）。`super(...)` 必须是子类构造器的第一条语句；如果父类没有无参构造器而子类又没显式调用，编译直接报错。
7. 因为框架要在「不知道你的类名」的前提下工作：Spring 按注解扫描并实例化 Bean（`Class.forName` + `newInstance` + 读 `@Component/@Autowired`）、MyBatis 把接口方法映射成 SQL、JUnit 找到 `@Test` 方法并调用。这些都必须运行时读取类型信息。代价：① 性能（比直接调用慢，所以框架会缓存 `Method`）；② 破坏封装（`setAccessible` 能碰私有成员）；③ 编译期检查失效（方法名写错只能在运行时报错）。
8. `ordinal()` 是常量**声明顺序**，一旦有人在中间插入或调整枚举常量顺序，所有历史数据都会错位，而且顺序信息本身没有业务含义。应该显式定义业务码字段（如 `code = 10/20/30`）并存这个值，读取时用 `ofCode` 转换回枚举。

</details>

## 验收标准

- [ ] `javac -encoding UTF-8`（或 `mvn compile`）零错误，`Main` 能从步骤 1 跑到「下一步该做什么」。
- [ ] 能不看代码写出 `Account` 这类带校验的封装类，并说清为什么不用裸露的 `public` 字段。
- [ ] 能解释「模板方法 + 多态」如何让 `Animal[]` 循环里的同一行代码产生不同输出。
- [ ] 能不看资料写出「接口 + 两个实现 + 工厂」，并说清它相比 `if-else` 的可维护性优势。
- [ ] 能正确重写 `equals` / `hashCode`，并准确预测只重写 `equals` 时 `HashSet` 的 `size()`。
- [ ] 能说清 `Integer` 缓存区间，知道 `Integer.valueOf(128) == Integer.valueOf(128)` 为 `false`。
- [ ] 能用反射调用一个私有方法，并说出框架依赖反射的三个具体场景与两条代价。
- [ ] 5 个 TODO 全部自己写过一遍，README 自测题 8 题都能讲清。
