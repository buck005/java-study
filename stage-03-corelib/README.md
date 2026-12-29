# 阶段 3：核心类库（Core Library）

> 目标读者：有 JavaScript / TypeScript 经验、第一次写 Java 的同学。
> 本阶段不讲语法糖，只讲**日常业务代码里每天都要用**的那批 JDK 类：字符串、数字、日期、集合、泛型、异常、IO。

## 学习目标

1. 能解释 `String` 为什么不可变，并在任何场合用 `equals` 而不是 `==` 比较内容。
2. 能说清 `Integer` 缓存陷阱、`null` 拆箱 NPE，并用 `BigDecimal` 正确做金额计算。
3. 能用 `java.time` 处理日期时间与时间戳，知道 `LocalDateTime` 与 `Instant` 的分工。
4. 能按场景选对集合：`ArrayList` / `LinkedList`、`HashSet` / `LinkedHashSet` / `TreeSet`、`HashMap` / `LinkedHashMap` / `TreeMap`。
5. 能画出 `HashMap` 的结构并口述一次 `put` 的全过程（扰动 → 桶定位 → 链表 → 扩容）。
6. 能写泛型类/方法并正确使用 `? extends` / `? super`，能自定义异常并用 try-with-resources 管资源，能用 `Files` 完成文件读写。

## 文件导读

| 文件 | 讲什么 | 阅读顺序 |
| --- | --- | --- |
| `src/main/java/com/javastudy/stage03/Main.java` | 阶段入口，按「步骤 N」串起全部 Demo | 先看一遍了解全局，再逐节运行 |
| `string/StringDemo.java` | 不可变、常量池与 `intern`、`==` vs `equals`、循环拼接代价、StringBuilder/Buffer、UTF-8 与 GBK 乱码 | 1 |
| `number/BigDecimalAndWrapperDemo.java` | 装箱拆箱、`Integer` 缓存、`null` 拆箱 NPE、`double` 误差、BigDecimal 构造/精度/舍入、金额分摊 | 2 |
| `datetime/DateTimeDemo.java` | `LocalDate`、`LocalTime`、`LocalDateTime`、`Instant`、`Duration`/`Period`、`DateTimeFormatter`、时区、旧 `Date` 对比 | 3 |
| `collection/ListDemo.java` | ArrayList vs LinkedList、四种遍历、`Arrays.asList` 定长陷阱、`List.of` 不可变 | 4 |
| `collection/SetDemo.java` | HashSet 去重原理（equals + hashCode 缺一不可）、LinkedHashSet 保序、TreeSet 的 Comparable / Comparator | 5 |
| `collection/MapDemo.java` | `getOrDefault` / `computeIfAbsent` / `merge`、entrySet 遍历、LinkedHashMap、TreeMap、按值排序 | 6 |
| `collection/HashMapPrincipleDemo.java` | 哈希扰动、`(n-1)&hash` 定位桶、碰撞链表、0.75 阈值扩容、树化规则（自写简化版 HashMap 打表观察） | 7 |
| `collection/IteratorDemo.java` | 迭代器遍历、for-each 本质、`ConcurrentModificationException` 与 `modCount`、`iterator.remove`、fail-fast | 8 |
| `generics/GenericsDemo.java` | 泛型类/方法/接口、类型擦除（`getClass` 对比）、通配符与 PECS、`new T()` 等限制、与 Object 强转对比 | 9 |
| `exception/ExceptionDemo.java` | 异常体系、受检 vs 运行时、try-catch-finally 顺序、finally 吞异常、try-with-resources、自定义异常与异常链、为什么不用 `printStackTrace` | 10 |
| `io/IoDemo.java` | `File`、字节流复制、字符流 + 缓冲流、转换流指定编码、序列化与 `serialVersionUID` | 11 |
| `nio/NioDemo.java` | `Path`/`Files`、`readString`/`writeString`、`Files.walk`、`copy`/`move`、Channel + ByteBuffer 的 `flip`/`clear` | 12 |
| `practice/Stage03Practice.java` | 6 个动手任务（TODO）+ 文件末尾的参考答案 | 13 |

> 每个类头都写了【本节目标】【阅读顺序】【观察点】，先读这三段，再跑代码。

## 运行方式

### 方式一：Maven（推荐）

```bash
# 进入本模块目录构建（只依赖父 pom 的配置，不涉及其他阶段模块）
cd stage-03-corelib
mvn -q clean compile

# 运行入口
java -cp target/classes com.javastudy.stage03.Main
```

也可以从工程根目录按模块构建（需要其他阶段模块的目录都存在）：

```bash
mvn -q -pl stage-03-corelib -am compile
java -cp stage-03-corelib/target/classes com.javastudy.stage03.Main
```

### 方式二：只用 JDK（不装 Maven 也能跑）

```bash
cd stage-03-corelib
find src/main/java -name "*.java" > sources.txt
javac -encoding UTF-8 -d out @sources.txt
java -cp out com.javastudy.stage03.Main
```

说明：

- 必须加 `-encoding UTF-8`，否则源码里的中文注释和字符串会编译报错或输出乱码。
- IO / NIO 两节的文件都会写到 `System.getProperty("java.io.tmpdir")/javastudy-stage03`，程序结束**不删除**，控制台会打印完整路径，方便你打开查看。
- 整个程序自己处理了所有异常，跑完不会中断；唯一的非固定输出是 `LocalDate.now()` 与 `Instant.now()` 这类系统时间。

## 动手任务

打开 `practice/Stage03Practice.java`，先别看文件末尾的「参考答案」，按顺序补完 6 个 TODO：

1. **词频统计**：统计文本里每个单词出现次数，按「次数降序、同次数按单词升序」输出（考察 `Map.merge` + `LinkedHashMap`）。
2. **去重保序**：把 `List` 去重且保留首次出现顺序（考察 `LinkedHashSet`）。
3. **分组求和**：`Map<String, List<Integer>>` → `Map<String, Integer>`，空列表得 0（考察遍历与 `null` 判断）。
4. **金额分摊**：100 元分给 3 人，每人 2 位小数，总额必须守恒（考察 `BigDecimal.divide` + 舍入模式）。
5. **统计行数**：统计某目录（含子目录）下所有 `.java` 文件的总行数（考察 `Files.walk` + `Files.lines`）。
6. **自定义异常 + 资源关闭**：读取文件第一行，失败时抛自定义异常并保留 cause（考察 try-with-resources 与异常链）。

补完后运行 `Main`，对照「步骤 13」的输出与期望值。全部一致即通过。

## 自测题

<details>
<summary>1. `String s = "a"; s += "b";` 之后，原来的 "a" 对象还变了吗？为什么？</summary>

没变。`String` 内部是 `private final byte[]`（JDK 9+），类也是 `final`，所有「修改」方法（`concat`、`replace`、`toUpperCase`）都返回**新对象**。`s += "b"` 等价于 `s = new StringBuilder().append(s).append("b").toString()`，只是把变量 `s` 的引用指向了新对象，原来的 "a" 仍留在常量池里可用。
</details>

<details>
<summary>2. `Integer a = 1000; Integer b = 1000; a == b` 是什么结果？换成 100 呢？</summary>

1000 时是 `false`，100 时是 `true`。`Integer` 的 `valueOf` 对 -128~127 返回内部缓存数组里的同一个对象，超出范围每次都 `new`。所以包装类比较一律用 `equals`（或先 `intValue()` 拆箱）；工程里也常因此写 `Objects.equals(a, b)`。
</details>

<details>
<summary>3. 为什么金额不能用 double？BigDecimal 的除法要注意什么？</summary>

`double` 是二进制浮点，`0.1`、`0.2` 无法精确表示，`0.1 + 0.2 != 0.3`，累加会放大误差。`BigDecimal` 用十进制存储，能精确表示。除法必须指定 `scale` 和 `RoundingMode`（如 `divide(b, 2, RoundingMode.HALF_UP)`），否则遇到循环小数会抛 `ArithmeticException`；另外构造要用字符串（`new BigDecimal("0.1")`），比较用 `compareTo` 而不是 `equals`（`equals` 会比 scale）。
</details>

<details>
<summary>4. `HashMap` 为什么容量必须是 2 的幂？扩容是多少倍？</summary>

因为定位桶用的是 `(n-1) & hash`，只有 `n` 是 2 的幂时 `n-1` 才是低位全 1 的掩码，此时 `(n-1)&hash` 恰好等于 `hash % n`，而位运算远快于取模。扩容是**翻倍**（`2n`），每个节点要么留在原下标 `i`，要么搬到 `i + oldCapacity`，JDK 8 用 `(hash & oldCap) == 0` 判断，无需重算哈希。
</details>

<details>
<summary>5. 遍历 `ArrayList` 时用 `list.remove(x)` 为什么会 `ConcurrentModificationException`？正确写法是什么？</summary>

`ArrayList` 内部有 `modCount` 记录结构性修改次数，迭代器创建时保存快照 `expectedModCount`，每次 `next()` 都检查两者是否一致。直接调 `list.remove` 只增加 `modCount`，下一次 `next()` 就发现不一致并抛异常。正确写法：`iterator.remove()`、JDK 8+ 的 `list.removeIf(...)`，或倒序下标删除。注意「删最后一个元素」有时不抛异常，那只是侥幸。
</details>

<details>
<summary>6. 类型擦除意味着什么？`? extends` 和 `? super` 分别能做什么？</summary>

擦除意味着泛型只存在于编译期，运行时 `List<String>` 和 `List<Integer>` 是同一个 `Class`，所以不能 `new T()`、不能 `new T[]`、不能 `instanceof List<String>`，而且用原始类型可以绕过检查、把错误推迟到运行期的 `ClassCastException`。通配符遵循 PECS：`? extends T` 是上界（只能读，读出来一定是 T），`? super T` 是下界（只能写，能接收 T 及其父类容器）。
</details>

<details>
<summary>7. `finally` 里写 `return` 有什么问题？</summary>

它会覆盖 `try`/`catch` 里的返回值，并且**直接吞掉正在抛出的异常**——调用方完全察觉不到出错，线上排障会非常痛苦。另外 `finally` 里修改局部变量并不会改变已计算好的返回值。规范做法：`finally` 只做资源清理，不 `return`、不 `throw`；资源关闭优先用 try-with-resources。
</details>

<details>
<summary>8. 字节流和字符流怎么选？为什么读写文本一定要显式指定编码？</summary>

字节流（`InputStream`/`OutputStream`）按 byte 搬运，不关心内容，适合图片、压缩包等二进制；字符流（`Reader`/`Writer`）会做编码转换，适合文本。不指定编码时 JDK 用平台默认编码（`new FileReader(...)` 就是如此），Windows 常见 GBK、Linux/macOS 常见 UTF-8，同一段中文在不同机器上写出来字节不同，读回来就会乱码。所以统一显式传 `StandardCharsets.UTF_8`。
</details>

## 验收标准

- [ ] 能不看代码解释 `String` 不可变带来的三个后果（常量池复用、线程安全、频繁拼接产生垃圾）。
- [ ] 能说出 `Integer` 缓存区间，并解释 `null` 拆箱 NPE 的两种常见触发场景。
- [ ] 能用 `BigDecimal` 写出「除法 + 舍入 + 分摊后总额守恒」的代码。
- [ ] 能区分 `LocalDateTime` 与 `Instant`，并说清跨时区为什么必须用 `ZonedDateTime`。
- [ ] 能按需求正确选集合，并解释 `Arrays.asList` 与 `List.of` 的区别。
- [ ] 能默画 `HashMap` 结构，完整口述 `put` 的 7 步流程与扩容规则。
- [ ] 能复现 `ConcurrentModificationException` 并给出 3 种正确删除写法。
- [ ] 能写出符合 PECS 的方法签名，并说明 `List<Object>` 与 `List<String>` 为什么没有继承关系。
- [ ] 能用一个 try-with-resources + 自定义异常 + cause 的方法完成「读文件并包装异常」。
- [ ] `practice/Stage03Practice.java` 的 6 个 TODO 全部完成，`Main` 步骤 13 输出与期望值一致。
