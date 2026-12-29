package com.javastudy.stage03.generics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 【本节目标】
 * 1. 会写泛型类、泛型方法、泛型接口，知道泛型解决了「到处强转」的问题。
 * 2. 理解类型擦除：泛型只在编译期存在，运行时都是 Object（或上界）。
 * 3. 掌握通配符 ? extends（只读）与 ? super（只写），并记住 PECS 原则。
 * 4. 知道哪些事做不到：new T()、new T[]、instanceof List<String>。
 *
 * 【阅读顺序】
 * 1. {@link #genericClass()}   泛型类
 * 2. {@link #genericMethod()}  泛型方法
 * 3. {@link #genericInterface()}  泛型接口
 * 4. {@link #typeErasure()}    类型擦除（本节重点）
 * 5. {@link #wildcard()}      通配符与 PECS
 * 6. {@link #limitations()}   泛型的限制
 * 7. {@link #compareWithObject()}  与 Object + 强转的对比
 *
 * 【观察点】
 * - 擦除那一节打印的两个 getClass() 完全相等，说明运行时确实没有泛型信息。
 * - 对比 JS/TS：TS 的泛型也只是编译期的，运行时同样被擦掉，这一点两者非常像；
 *   区别是 Java 的擦除更彻底（连 List<String> 的 class 都只剩 List）。
 */
public class GenericsDemo {

    public static void run() {
        genericClass();
        genericMethod();
        genericInterface();
        typeErasure();
        wildcard();
        limitations();
        compareWithObject();
    }

    /** 泛型类：把类型参数写在类名后面，字段、方法、返回值都能用它。 */
    private static void genericClass() {
        System.out.println("---- 1. 泛型类 ----");

        Box<String> stringBox = new Box<>("hello");
        Box<Integer> intBox = new Box<>(42);
        System.out.println("Box<String>  = " + stringBox.get() + "，取出来直接是 String，不需要强转");
        System.out.println("Box<Integer> = " + intBox.get() + "  + 1 = " + (intBox.get() + 1));

        // 泛型类也可以带多个类型参数
        Pair<String, Integer> pair = new Pair<>("age", 28);
        System.out.println("Pair = " + pair + "，key = " + pair.key() + "，value = " + pair.value());

        // 放进同一容器时用泛型，取出来就是对的类型
        List<Box<String>> boxes = new ArrayList<>();
        boxes.add(new Box<>("a"));
        boxes.add(new Box<>("b"));
        StringBuilder joined = new StringBuilder();
        for (Box<String> box : boxes) {
            joined.append(box.get());
        }
        System.out.println("遍历 List<Box<String>> 得到 = " + joined);

        System.out.println("对照 TS：class Box<T> { constructor(public value: T) {} } —— 写法几乎一致");
    }

    /** 泛型方法：类型参数写在返回值之前，和类是否泛型无关。 */
    private static void genericMethod() {
        System.out.println("\n---- 2. 泛型方法 ----");

        // 调用时类型参数由实参推断，通常不用显式写
        String[] strings = {"b", "a", "c"};
        System.out.println("first(strings) = " + first(strings));
        System.out.println("显式指定类型：GenericsDemo.<Integer>first(new Integer[]{1, 2}) = "
                + GenericsDemo.<Integer>first(new Integer[]{1, 2}));

        System.out.println("max(List<Integer>) = " + max(Arrays.asList(3, 9, 5)) + "  -> 上界 ? extends Comparable 才能比较");
        System.out.println("max(List<String>)  = " + max(Arrays.asList("apple", "pear", "fig")));

        // 泛型方法的类型参数只在该方法内有效
        System.out.println("第一个元素（List） = " + firstOf(Arrays.asList("x", "y")));

        // 可变参数 + 泛型：JDK 的 List.of 就是这种签名
        System.out.println("asList 变体 = " + listOf("a", "b", "c"));
    }

    /** 泛型接口：实现类可以选择「指定具体类型」或「继续泛型」。 */
    private static void genericInterface() {
        System.out.println("\n---- 3. 泛型接口 ----");

        Converter<String, Integer> toInt = new StringToIntConverter();
        System.out.println("StringToIntConverter.convert(\"123\") = " + toInt.convert("123"));

        Converter<Integer, String> toStr = new IntToStringConverter();
        System.out.println("IntToStringConverter.convert(456) = " + toStr.convert(456));

        // 实现类继续泛型：IdentityConverter<T> 原样返回
        Converter<String, String> identity = new IdentityConverter<>();
        System.out.println("IdentityConverter.convert(\"same\") = " + identity.convert("same"));

        // 链式组合两个转换器：泛型让类型在编译期就串起来
        Converter<String, String> chained = toInt.andThen(toStr);
        System.out.println("链式转换 convert(\"789\") = " + chained.convert("789"));

        System.out.println("对照 TS：interface Converter<A, B> { convert(a: A): B } —— 概念完全一致");
    }

    /**
     * 类型擦除：编译后泛型参数全部被替换成 Object（或它的上界），并插入必要的强制转换。
     * 后果：运行时无法区分 List<String> 和 List<Integer>，也无法 new T()。
     */
    private static void typeErasure() {
        System.out.println("\n---- 4. 类型擦除 ----");

        List<String> strings = new ArrayList<>();
        strings.add("hello");        // 先放一个正常元素，用于对比「第一取出成功、第二才炸」
        List<Integer> integers = new ArrayList<>();
        System.out.println("strings.getClass() = " + strings.getClass().getName());
        System.out.println("integers.getClass() = " + integers.getClass().getName());
        System.out.println("两者是同一个 Class 对象吗 ? " + (strings.getClass() == integers.getClass()));

        System.out.println("new Box<String>().getClass() == new Box<Integer>().getClass() ? "
                + (new Box<String>("a").getClass() == new Box<Integer>(1).getClass()));
        System.out.println("-> 泛型只活在编译期，运行时 ArrayList 里装的都是 Object");

        // 绕过编译器检查的经典方式：通过原始类型/反射把一个 Integer 塞进 List<String>
        @SuppressWarnings({"rawtypes", "unchecked"})
        List raw = strings;          // 原始类型，泛型检查被关掉
        raw.add(123);
        System.out.println("往「List<String>」里塞了 123，size = " + strings.size() + "（编译期检查被绕过）");
        try {
            String bad = strings.get(0);
            System.out.println("取出第一个元素成功：" + bad);
            // 取第二个元素时，编译器插入的 (String) 强转就会失败
            System.out.println("取出第二个元素：" + strings.get(1));
        } catch (ClassCastException ex) {
            System.out.println("遍历/取出时才炸：ClassCastException —— 擦除导致检查被推迟到运行期");
        }

        // 擦除的代价：不能在运行时判断泛型实参
        System.out.println("所以 list instanceof List<String> 编译不过；instanceof List<?> 才可以："
                + (strings instanceof List<?>));

        System.out.println("对照 TS：TS 里 const a: Array<string> 和 Array<number> 运行时也都只是 Array");
    }

    /**
     * 通配符：? extends T 表示「T 或它的子类」（上界，只适合读），
     * ? super T 表示「T 或它的父类」（下界，只适合写）。这就是 PECS：
     * Producer Extends, Consumer Super —— 生产数据（读）用 extends，消费数据（写）用 super。
     */
    private static void wildcard() {
        System.out.println("\n---- 5. 通配符与 PECS ----");

        List<Integer> ints = Arrays.asList(1, 2, 3);
        List<Double> doubles = Arrays.asList(1.5, 2.5);
        System.out.println("sum(List<? extends Number>) 对 List<Integer> = " + sum(ints));
        System.out.println("sum(List<? extends Number>) 对 List<Double>  = " + sum(doubles));
        System.out.println("-> 因为读出来的元素一定是 Number，所以能安全调用 doubleValue()");

        // 为什么 ? extends 不能写入：容器可能是 List<Double>，塞 Integer 就破坏类型安全
        List<Number> numbers = new ArrayList<>(Arrays.asList(1, 2.5));
        fillWithOnes(numbers);   // List<? super Integer> 接受 List<Number>
        System.out.println("addAll 到 List<Number>（? super Integer）后 = " + numbers);

        List<Object> objects = new ArrayList<>();
        fillWithOnes(objects);   // 也接受 List<Object>
        System.out.println("addAll 到 List<Object>（? super Integer）后 = " + objects);

        System.out.println("PECS 口诀：");
        System.out.println("  只读取 -> List<? extends T>（生产者）");
        System.out.println("  只写入 -> List<? super T>  （消费者）");
        System.out.println("  既读又写 -> 别用通配符，直接写 List<T>");
        System.out.println("JDK 例子：Collections.copy(List<? super T> dest, List<? extends T> src) 完美体现 PECS");

        // 注意 List<Object> 与 List<String> 之间没有继承关系，这是和数组最大的区别
        Object[] objectArray = new String[1];   // 数组是协变的，编译通过
        try {
            objectArray[0] = 1;                 // 运行期才炸
        } catch (ArrayStoreException ex) {
            System.out.println("数组协变：String[] 赋给 Object[] 能编译，但存 Integer 时运行期 ArrayStoreException");
        }
        System.out.println("集合不是协变的，所以需要通配符显式表达「方向」，反而在编译期就安全");
    }

    /** 泛型的限制：不能 new T()、不能 new T[]、不能对泛型做 instanceof、基本类型不能当类型参数。 */
    private static void limitations() {
        System.out.println("\n---- 6. 泛型的限制 ----");

        System.out.println("1) 不能 new T()：擦除后构造器不知道 T 是什么，必须传入 Class<T> 用反射创建");
        System.out.println("   正确写法：T instance = clazz.getDeclaredConstructor().newInstance();");
        Holder<String> holder = new Holder<>(String.class);
        System.out.println("   通过 Class 令牌创建：" + holder.createDefault().getClass().getSimpleName()
                + "，默认值 = [" + holder.createDefault() + "]");

        System.out.println("2) 不能 new T[]：只能用 (T[]) new Object[n] 强转，会有 unchecked 警告");
        String[] strings = newArray(String.class, 3);
        System.out.println("   newArray 长度 = " + strings.length + "，元素 = "
                + Arrays.toString(strings) + "（由 Array.newInstance 正确创建了 String[]）");

        System.out.println("3) 不能 static 字段使用类的类型参数：static 属于类，而 T 属于实例");
        System.out.println("4) 基本类型不能当类型参数：List<int> 不合法，必须 List<Integer>（这也是包装类存在的原因之一）");
        System.out.println("5) 不能重载「擦除后签名相同」的方法：f(List<String>) 与 f(List<Integer>) 会编译冲突");
        System.out.println("6) 异常类不能是泛型：catch (T e) 不合法");
    }

    /** 不用泛型时只能靠 Object + 强转：编译期发现不了错误，运行期才炸。 */
    private static void compareWithObject() {
        System.out.println("\n---- 7. 与「Object + 强转」的对比 ----");

        // 1) Object 版本：谁都能放，取出时必须强转
        List objectList = new ArrayList();
        objectList.add("hello");
        objectList.add(42);          // 类型混装，编译器不管
        System.out.println("Object 列表 = " + objectList);
        try {
            String first = (String) objectList.get(0);
            String second = (String) objectList.get(1);   // 运行期 ClassCastException
            System.out.println("不会执行：" + first + second);
        } catch (ClassCastException ex) {
            System.out.println("Object 版本：强转 Integer 成 String -> ClassCastException（运行期才暴露）");
        }

        // 2) 泛型版本：混装直接编译失败（这里用注释说明，代码本身写不出来）
        List<String> typed = new ArrayList<>();
        typed.add("hello");
        // typed.add(42);  // 编译错误：incompatible types，错误被提前到写代码时
        System.out.println("泛型版本 = " + typed + "，错误在编译期就被拦住");

        System.out.println("结论：泛型把「运行期的 ClassCastException」变成「编译期的类型错误」，");
        System.out.println("顺带省掉了满屏的 (String) 强转 —— 这正是它在集合里最重要的价值");
    }

    // ---------------- 泛型方法 ----------------

    /** 简单泛型方法：返回值类型由调用方推断。 */
    private static <T> T first(T[] array) {
        return array.length == 0 ? null : array[0];
    }

    private static <T> T firstOf(List<T> list) {
        return list.isEmpty() ? null : list.get(0);
    }

    /** 带类型上界的泛型方法：只有实现了 Comparable 的类型才能比大小。 */
    private static <T extends Comparable<T>> T max(List<T> list) {
        T result = list.get(0);
        for (T item : list) {
            if (item.compareTo(result) > 0) {
                result = item;
            }
        }
        return result;
    }

    /** 泛型 + 可变参数（会有一个 unchecked 警告，JDK 的 @SafeVarargs 就是干这个的）。 */
    @SafeVarargs
    private static <T> List<T> listOf(T... items) {
        return new ArrayList<>(Arrays.asList(items));
    }

    // ---------------- 通配符方法 ----------------

    /** 只读场景：List<? extends Number> 能接收 List<Integer> / List<Double>。 */
    private static double sum(List<? extends Number> numbers) {
        double total = 0;
        for (Number number : numbers) {
            total += number.doubleValue();
        }
        return total;
    }

    /** 只写场景：List<? super Integer> 能接收 List<Integer> / List<Number> / List<Object>。 */
    private static void fillWithOnes(List<? super Integer> target) {
        target.add(1);
        target.add(1);
    }

    /** 用 Class 令牌 + 反射创建泛型数组，这是 JDK 内部（如 List.toArray）的做法。 */
    @SuppressWarnings("unchecked")
    private static <T> T[] newArray(Class<T> type, int length) {
        return (T[]) java.lang.reflect.Array.newInstance(type, length);
    }

    // ---------------- 泛型类型定义 ----------------

    /** 泛型类。 */
    static final class Box<T> {
        private T value;

        Box(T value) {
            this.value = value;
        }

        T get() {
            return value;
        }

        void set(T value) {
            this.value = value;
        }
    }

    /** 双类型参数的泛型类，字段本身就承载了类型信息，不需要 getter 也能读。 */
    record Pair<K, V>(K key, V value) {
    }

    /** 泛型接口 + 默认方法实现链式组合。 */
    interface Converter<T, R> {
        R convert(T source);

        default <V> Converter<T, V> andThen(Converter<R, V> next) {
            return source -> next.convert(this.convert(source));
        }
    }

    /** 实现类可以直接把类型参数写死，调用方就少一层心智负担。 */
    static final class StringToIntConverter implements Converter<String, Integer> {
        @Override
        public Integer convert(String source) {
            return Integer.parseInt(source);
        }
    }

    static final class IntToStringConverter implements Converter<Integer, String> {
        @Override
        public String convert(Integer source) {
            return "值=" + source;
        }
    }

    /** 实现类也可以继续泛型，把类型决定权交给调用方。 */
    static final class IdentityConverter<T> implements Converter<T, T> {
        @Override
        public T convert(T source) {
            return source;
        }
    }

    /** 演示「不能 new T()」的替代方案：用 Class 令牌。 */
    static final class Holder<T> {
        private final Class<T> type;

        Holder(Class<T> type) {
            this.type = type;
        }

        T createDefault() {
            try {
                return type.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException ex) {
                // 这里不捕获具体异常细节，交给调用方判断；示例里不会走到这一步
                throw new IllegalStateException("无法创建 " + type.getName(), ex);
            }
        }
    }
}
