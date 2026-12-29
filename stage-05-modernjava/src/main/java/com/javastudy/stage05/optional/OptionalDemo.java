package com.javastudy.stage05.optional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 【本节目标】
 * 1. 会用 of / ofNullable / empty 三种创建方式，并知道 of(null) 会抛 NPE。
 * 2. 会用 map / flatMap / filter 把「判空 + 取值」的嵌套 if 改写成链式。
 * 3. 分清 orElse / orElseGet / orElseThrow，并用打印证明 orElseGet 的惰性。
 * 4. 会用 ifPresent / ifPresentOrElse 消费值。
 * 5. 记住 Optional 的反模式：不要当字段、不要当方法参数、不要 isPresent() + get()。
 *
 * 【阅读顺序】
 * creating -> transforming -> defaultValue -> consuming -> antiPatterns
 *
 * 【观察点】
 * - Optional.of("x").orElse(expensive()) 也会执行 expensive()，orElseGet 不会。
 * - Optional 表达的是「方法返回值可能没有」，不是「这个变量可以为空」。
 * - 与 JS 对照：Optional 类似 `?.` 的安全链，但它是显式类型，编译器会逼你处理「空」这个分支。
 */
public class OptionalDemo {

    record Address(String city) {
    }

    record Account(String username, Address address) {
    }

    public static void run() {
        System.out.println("[1] 创建 Optional");
        creating();
        System.out.println("[2] 转换：map / flatMap / filter");
        transforming();
        System.out.println("[3] 兜底：orElse / orElseGet / orElseThrow");
        defaultValue();
        System.out.println("[4] 消费：ifPresent / ifPresentOrElse");
        consuming();
        System.out.println("[5] 反模式与正确姿势");
        antiPatterns();
    }

    private static void creating() {
        Optional<String> present = Optional.of("java");
        Optional<String> nullable = Optional.ofNullable(null);
        Optional<String> empty = Optional.empty();
        System.out.println("  Optional.of -> " + present);
        System.out.println("  Optional.ofNullable(null) -> " + nullable);
        System.out.println("  Optional.empty() -> " + empty);
        System.out.println("  三者 isPresent：" + present.isPresent() + " / " + nullable.isPresent() + " / " + empty.isPresent());

        try {
            Optional.of(null);
        } catch (NullPointerException e) {
            System.out.println("  Optional.of(null) 直接抛 NullPointerException：它用于「我确定有值」，传 null 属于 bug，尽早暴露");
        }
        // 选择规则：确定非空用 of（相当于断言），可能为空用 ofNullable（最常见），明确没有用 empty。
    }

    private static void transforming() {
        Account account = new Account("zhangsan", new Address("杭州"));

        // map：值存在才执行，不存在直接把空 Optional 传下去（短路）
        Optional<String> city = Optional.of(account).map(Account::address).map(Address::city);
        System.out.println("  map 链取城市：" + city.orElse("未知"));

        Account noAddress = new Account("lisi", null);
        Optional<String> noCity = Optional.of(noAddress).map(Account::address).map(Address::city);
        System.out.println("  address 为 null 时 map 链安全返回：" + noCity);

        // flatMap：当「取值方法本身已经返回 Optional」时用，避免套娃 Optional<Optional<T>>
        Optional<String> flat = Optional.of(account).flatMap(OptionalDemo::findCity);
        Optional<Optional<String>> nested = Optional.of(account).map(OptionalDemo::findCity);
        System.out.println("  flatMap 直接得到 Optional<String>：" + flat.orElse("未知"));
        System.out.println("  map 却得到 Optional<Optional<String>>，取值要 nested.get().get()：" + nested.get().get());
        System.out.println("  所以「取值方法本身返回 Optional」时只能用 flatMap，否则类型套娃、判空更麻烦");

        // filter：条件不满足就变成空 Optional
        System.out.println("  filter 城市是杭州：" + city.filter("杭州"::equals).orElse("不匹配"));
        System.out.println("  filter 城市是上海：" + city.filter("上海"::equals).orElse("不匹配"));

        // 与 JS 对照：`account?.address?.city ?? '未知'` 一行就能写完，Java 因为类型系统更啰嗦，
        // 但好处是「可能为空」这件事写在返回值类型上，调用方无法忽略。
    }

    private static void defaultValue() {
        Optional<String> present = Optional.of("有值");
        Optional<String> empty = Optional.empty();

        System.out.println("  orElse：存在时返回内部值 = " + present.orElse("兜底"));
        System.out.println("  orElse：为空时返回兜底 = " + empty.orElse("兜底"));

        System.out.println("  下面这行会看到兜底方法被调用，即使 Optional 里已经有值：");
        String withValue = present.orElse(expensiveDefault());
        System.out.println("  结果仍然是：" + withValue);

        System.out.println("  换成 orElseGet（传 Supplier，惰性）：");
        String withValueLazy = present.orElseGet(OptionalDemo::expensiveDefault);
        System.out.println("  结果仍然是：" + withValueLazy);

        // 结论：orElse 的参数是「值」，方法参数一定会在调用前算好；
        // orElseGet 的参数是「函数」，只有真的为空才调用。
        // 坑：如果兜底值是查库/建对象这类昂贵操作，用 orElse 会在「明明有值」时也白跑一次。

        try {
            Optional.empty().orElseThrow(() -> new IllegalStateException("账户不存在"));
        } catch (IllegalStateException e) {
            System.out.println("  orElseThrow 抛出：" + e.getMessage() + "（业务代码里最常用这种，把空转成明确的异常）");
        }

        try {
            Optional.empty().orElseThrow();
        } catch (java.util.NoSuchElementException e) {
            System.out.println("  orElseThrow() 无参版本抛 NoSuchElementException（JDK 10+），一般还是带消息更好");
        }
    }

    private static String expensiveDefault() {
        System.out.println("    >>> expensiveDefault() 被调用了（这就是不惰性的代价）");
        return "默认值";
    }

    private static void consuming() {
        Optional<String> present = Optional.of("hello");
        Optional<String> empty = Optional.empty();

        present.ifPresent(v -> System.out.println("  ifPresent 消费：" + v));
        empty.ifPresent(v -> System.out.println("  这行不会打印"));

        // ifPresentOrElse（JDK 9+）：有值/无值两条路都写，比 if-else 更紧凑
        present.ifPresentOrElse(
                v -> System.out.println("  ifPresentOrElse 有值分支：" + v),
                () -> System.out.println("  ifPresentOrElse 无值分支")
        );
        empty.ifPresentOrElse(
                v -> System.out.println("  ifPresentOrElse 有值分支"),
                () -> System.out.println("  ifPresentOrElse 无值分支")
        );

        // filter+ifPresent 组合是「满足条件才做事」的简洁写法
        present.filter(v -> v.length() > 3).ifPresent(v -> System.out.println("  满足长度条件才处理：" + v));
    }

    private static void antiPatterns() {
        Optional<String> opt = Optional.of("value");

        // 反模式 1：isPresent + get，等于把 null 判断换个写法，没有任何收益，还多了两次调用
        if (opt.isPresent()) {
            String bad = opt.get();
            System.out.println("  反模式 isPresent+get：" + bad + "（应该直接 map/ifPresent/orElse）");
        }

        // 反模式 2：把 Optional 当字段或方法参数
        // 字段：Optional 没有实现 Serializable，很多框架（JPA/MyBatis）也不认识它，
        //       而且「一个 Optional 字段」本质上等价于「这个字段可以是 null」，用 null 更简单。
        // 参数：调用方被迫包一层 Optional.ofNullable，接口更难用；参数为空应该用重载或校验。
        System.out.println("  反模式提醒：Optional 只用于「方法返回值」，不要用于字段、参数、集合元素");

        // 反模式 3：Optional.ofNullable(list).map(List::size) 这种「为了用 Optional 而用」，
        // 如果数据是集合，空集合比 Optional<List> 更好用（调用方不用再拆一层）。

        // 反模式 4：Optional 里包集合还要再判空，说明返回值设计有问题
        List<String> emptyList = List.of();
        System.out.println("  空集合直接返回 List.of() 即可，调用方 for 循环天然安全：" + emptyList.size());

        // 正确姿势总结：
        // 1) 返回值可能没有 -> 返回 Optional，让调用方必须处理
        // 2) 有默认值 -> orElse（常量）或 orElseGet（需要计算）
        // 3) 必须存在 -> orElseThrow，把空变成明确业务异常
        // 4) 只是要消费 -> ifPresent / ifPresentOrElse
        // 5) 集合类返回值永远返回空集合而不是 null 或 Optional<List>

        Map<String, String> cache = Map.of("k1", "v1");
        // 从 Map 取值时就是典型的「可能没有」，但 Map.get 返回 null，
        // 这里用 ofNullable 包住即可获得链式能力（注意 key 存在但值为 null 时也是空）
        String value = Optional.ofNullable(cache.get("k2")).orElse("缓存未命中");
        System.out.println("  Map 取值兜底：" + value);
    }

    /** 模拟「按用户名查城市」这种一定可能查不到的方法：返回值就用 Optional 表达 */
    private static Optional<String> findCity(Account account) {
        return account.address() == null ? Optional.empty() : Optional.of(account.address().city());
    }
}
