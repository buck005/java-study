# 阶段 1：Java 语法基础

> 面向「有前端经验、第一次认真写 Java」的读者。本阶段只解决一件事：把 JS/TS 的语法直觉，替换成 Java 的语法直觉。
> 全部代码只用 JDK 21 标准库，不引入任何第三方依赖。

## 学习目标

1. 能不查资料写出变量声明、类型转换、条件与循环，并解释「为什么 Java 里 `if (1)` 编译不过」。
2. 记住 8 种基本类型的区别，能说清整数除法截断、取模符号、整数溢出、浮点精度这四个坑。
3. 能正确使用一维/二维数组和 `Arrays` 工具类，知道数组长度固定、为什么需要 `ArrayList`（阶段 3）。
4. 能定义方法、使用重载与可变参数、写递归，并能用一句话讲清「Java 只有值传递」。
5. 能说清 `String` 为什么不可变、`==` 和 `equals` 的区别，并在循环拼接时主动选择 `StringBuilder`。
6. 完成 6 道动手任务，写出能跑通的代码而不是「看懂了」。

## 文件导读

阅读顺序按下表从上到下。`Main` 会把所有 Demo 顺序跑一遍，建议一边运行一边读对应文件。

| 文件 | 讲什么 | 阅读顺序 |
| --- | --- | --- |
| `pom.xml` | 模块坐标，父工程统一管 Java 21 与编码，本模块零依赖 | 0（先确认能编译） |
| `src/main/java/com/javastudy/stage01/Main.java` | 阶段唯一入口，按 7 个步骤串起全部示例 | 1（先跑起来） |
| `basics/VariableDemo.java` | 8 种基本类型、字面量与下划线、类型转换与精度丢失、`int` 溢出、`var`、字段默认值 vs 局部变量 | 2 |
| `basics/OperatorDemo.java` | 算术（整数除法 / 取模负数）、`++`/`--`、关系与逻辑短路、位运算、三元、`instanceof` 模式匹配 | 3 |
| `basics/FlowControlDemo.java` | `if/else`、`switch` 穿透、`switch` 表达式（`->` 与 `yield`）、三种循环、`break/continue`、带标签的 `break` | 4 |
| `basics/ArrayDemo.java` | 一维/二维数组、`length`、遍历、`Arrays` 工具类、越界异常、数组是对象（引用传递现象） | 5 |
| `basics/MethodDemo.java` | 方法定义、重载、可变参数、递归（阶乘 / 斐波那契）、值传递（基本类型 vs 引用类型） | 6 |
| `basics/StringBasicDemo.java` | 不可变性、常量池与 `==` 陷阱、编译期拼接优化、`+` 与 `StringBuilder` 性能对比、常用 API | 7 |
| `practice/Stage01Practice.java` | 6 个 TODO 任务 + 文件末尾的参考答案（`Answers` 内部类） | 8（动手） |
| `README.md` | 本文件：目标、导读、运行方式、任务、自测题、验收标准 | 随时回看 |

### 术语速查（第一次出现的地方都解释过，这里汇总）

- **基本类型（primitive type）**：`byte/short/int/long/float/double/char/boolean`，直接存值，不是对象，没有方法可调。对比 JS 只有 `number`（双精度浮点）。
- **引用类型（reference type）**：对象、数组、`String`、包装类等，变量里存的是「指向对象的引用」（可以理解为 JS 的对象引用）。
- **包装类（wrapper class）**：每个基本类型对应的对象版本，如 `int` → `Integer`。集合里只能放对象，所以要装箱/拆箱。
- **自动装箱 / 拆箱（autoboxing / unboxing）**：`Integer i = 1;` 自动装箱，`int n = i;` 自动拆箱。拆箱遇到 `null` 会 `NullPointerException`。
- **编译期 / 运行期**：`javac` 只做语法与类型检查（编译期），真正执行是 `java`（运行期）。`int` 溢出、数组越界都是运行期才暴露。
- **字符串常量池（string pool）**：JVM 里一块存放字符串字面量的区域，相同字面量复用同一个对象，这是 `==` 有时为 `true` 的原因。

## 运行方式

### 方式一：Maven（推荐，在工程根目录）

```bash
# 只编译本模块（父 pom 已声明 modules，会自动带上 parent）
mvn -q -pl stage-01-basic -am compile

# 运行入口类
java -cp stage-01-basic/target/classes com.javastudy.stage01.Main
```

### 方式二：只用 JDK（不装 Maven 也能跑）

```bash
cd stage-01-basic
find src/main/java -name "*.java" > sources.txt
javac -encoding UTF-8 -d out @sources.txt
java -cp out com.javastudy.stage01.Main
```

> 必须带 `-encoding UTF-8`：源码里有中文注释和字符串，Windows 默认编码不是 UTF-8 时会编译报「编码 GBK 的不可映射字符」。

## 动手任务

打开 `src/main/java/com/javastudy/stage01/practice/Stage01Practice.java`，先只写 TODO 部分，写完再对照文件末尾的 `Answers`。

| 任务 | 要求 | 提示关键词 |
| --- | --- | --- |
| 任务 1 | 判断闰年（`isLeapYear`） | `%`、`&&` 优先级、`\|\|` 两侧加括号 |
| 任务 2 | 打印九九乘法表（`printMultiplicationTable`） | 双重 `for`、`StringBuilder` 行内拼接 |
| 任务 3 | 数组去重并升序排序（`dedupAndSort`） | `Arrays.sort`、排序后重复相邻、`Arrays.copyOf` 截断 |
| 任务 4 | 反转句子中的单词顺序（`reverseWords`） | `strip()`、`split("\\s+")`（参数是正则）、倒序拼接 |
| 任务 5 | 递归求斐波那契（`fibonacci`） | 终止条件 `n <= 1`、`long` 返回值、想想为什么慢 |
| 任务 6 | 二维数组转置（`transpose`） | 新数组 `[列][行]`、下标互换 |

验收方式：`Main` 的「步骤 7」会打印参考答案的输出，用同样的输入调用你自己的 TODO 方法，结果一致即可。

## 自测题

1. `int a = 7; int b = 2;` 那么 `a / b` 和 `a % b` 分别是多少？`-7 % 2` 呢？
2. `Integer.MAX_VALUE + 1` 会怎样？为什么 Java 不报错？想让溢出报错该用什么方法？
3. `String s1 = "ja" + "va"; String p = "ja"; String s2 = p + "va";` 那么 `s1 == "java"` 和 `s2 == "java"` 分别是什么？
4. 为什么 `if (list.size())` 在 Java 里编译不过，而 JS 里 `if (arr.length)` 很常见？
5. 一个方法 `void change(int[] arr)` 里写了 `arr = new int[]{9,9,9};`，调用方看到的数组会变吗？为什么？
6. `switch` 的箭头形式（`case 1 -> ...`）和传统冒号形式最大的两个区别是什么？
7. `String` 为什么设计成不可变？带来什么好处？代价是什么？
8. 循环里拼接 1 万次字符串，为什么要用 `StringBuilder` 而不是 `+=`？

<details>
<summary>参考答案（先自己回答，再展开）</summary>

1. `a / b` 是 `3`（整数除法直接截断小数），`a % b` 是 `1`；`-7 % 2` 是 `-1`，因为余数的符号跟随被除数（满足 `-7 == (-7/2)*2 + (-1)`）。
2. 结果静默变成 `Integer.MIN_VALUE`（`-2147483648`），因为 Java 的整数运算是固定 32 位、按补码回绕，抛弃溢出位而不抛异常。想让溢出报错用 `Math.addExact`，它会抛 `ArithmeticException`。
3. `s1 == "java"` 是 `true`（两部分都是字面量，编译期折叠成同一个常量池对象）；`s2 == "java"` 是 `false`（有变量参与，运行时拼接产生堆上的新对象）。比较内容都应该用 `equals`。
4. Java 的条件表达式必须是 `boolean`，没有 JS 的「真值/假值」隐式转换，`int` 不能当条件；要写成 `if (list.size() > 0)`。这条规则消灭了 `if ("")`、`if (0)` 这类语义模糊的代码。
5. 不会变。Java 只有值传递，方法拿到的是「数组引用的副本」，`arr = new int[]{...}` 只是让副本指向新对象，调用方的变量仍然指向原数组。但如果写 `arr[0] = 9;`，就会改变原数组的内容（两者指向同一对象）。
6. ① 不会穿透（不需要 `break`）；② 它是表达式、本身有值，多行分支要用 `yield` 交回值，而且编译器会检查分支是否穷尽。传统形式是语句、需要 `break`、不检查穷尽性。
7. 内部用 `final` 字节数组保存且不暴露修改入口。好处：可以安全共享（常量池）、可做 `HashMap` 的 key、天然线程安全、`hashCode` 可以缓存。代价：每次「修改」都创建新对象，循环拼接会产生大量临时垃圾，所以要用 `StringBuilder`。
8. `+=` 每次都会新建一个 `String` 并把旧内容全部复制一遍，n 次循环是 O(n²) 的时间和大量垃圾对象；`StringBuilder` 内部维护可扩容数组，追加均摊 O(1)。跑一遍 `StringBasicDemo.demoPerformance()` 能看到数量级差异。

</details>

## 验收标准

- [ ] `javac -encoding UTF-8`（或 `mvn compile`）零错误，`Main` 能从步骤 1 跑到「下一步该做什么」。
- [ ] 能不看笔记说出 8 种基本类型，并解释 `byte` 为什么装不下 200。
- [ ] 能当场写出九九乘法表和数组去重排序，边界输入（空数组、全重复）都不出错。
- [ ] 能用自己的话讲清「值传递」，并准确预测 `changePrimitive` / `changeName` / `reassignPerson` 三个方法的输出。
- [ ] 能解释 `s1 == s2` 与 `s1.equals(s2)` 的区别，知道 `Integer` 缓存区间陷阱的存在（阶段 2 会实测）。
- [ ] 6 个 TODO 全部自己写过一遍，README 自测题 8 题都能讲清。
