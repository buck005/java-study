package com.javastudy.stage05.modern;

/**
 * 【本节目标】
 * 1. 用 sealed interface + permits + record 表达「形状只有这几种」的封闭继承体系。
 * 2. 用 switch 模式匹配 + record 解构，一次拿到类型与字段，不再写强制转换。
 * 3. 用 when 守卫条件处理「同一类型的不同情况」。
 * 4. 理解穷尽性检查：sealed 之后 switch 不需要 default，新增子类型会在编译期报错。
 * 5. 复习 instanceof 模式匹配（JDK 16 正式），对比老写法。
 *
 * 【阅读顺序】
 * sealedHierarchy -> oldStyleInstanceof -> switchPattern -> guardCondition -> nestedDeconstruction -> exhaustiveness
 *
 * 【观察点】
 * - record 解构是「按组件顺序」绑定的，Circle(double r) 里的 r 就是 radius。
 * - switch 模式匹配对 null 也会抛 NPE，除非显式写 case null。
 * - 穷尽性只对 sealed 类型成立；普通接口仍然必须写 default。
 */
public class PatternMatchingDemo {

    /**
     * sealed 接口：用 permits 明确列出「只允许这几个实现」。
     * 为什么要 sealed：业务模型本来就不该被随便扩展（比如支付方式只有那几种），
     * 限制住之后编译器才能替我们检查 switch 是否覆盖了所有情况。
     */
    sealed interface Shape permits Circle, Rectangle, Triangle {
    }

    record Circle(double radius) implements Shape {
    }

    record Rectangle(double width, double height) implements Shape {
    }

    record Triangle(double a, double b, double c) implements Shape {
    }

    /** 嵌套的 record 用于演示多层解构 */
    record Address(String city) {
    }

    record Customer(String name, Address address) {
    }

    record Order(long id, Customer customer) {
    }

    public static void run() {
        System.out.println("[1] sealed 继承体系");
        sealedHierarchy();
        System.out.println("[2] instanceof 模式匹配：新老写法对比");
        oldStyleInstanceof();
        System.out.println("[3] switch 模式匹配 + record 解构");
        switchPattern();
        System.out.println("[4] when 守卫条件");
        guardCondition();
        System.out.println("[5] 嵌套解构");
        nestedDeconstruction();
        System.out.println("[6] 穷尽性检查与 null");
        exhaustiveness();
    }

    private static void sealedHierarchy() {
        java.util.List<Shape> shapes = java.util.List.of(new Circle(1), new Rectangle(2, 3), new Triangle(3, 4, 5));
        shapes.forEach(s -> System.out.println("  " + s + " -> " + s.getClass().getSimpleName()));
        System.out.println("  permits 列表：Circle / Rectangle / Triangle，其它类无法 implements Shape");
        System.out.println("  同理可以用 sealed class，子类只能是 final / sealed / non-sealed 三种之一");
        // non-sealed 的意思是「我这个分支重新开放继承」，用于混合场景（部分封闭、部分可扩展）
    }

    /** 老写法：instanceof 判断 + 强制转换 + 声明临时变量，三行干一件事，还容易写错类型 */
    private static String oldStyleArea(Shape shape) {
        if (shape instanceof Circle) {
            Circle circle = (Circle) shape;
            return "老写法 Circle 面积=" + String.format("%.2f", area(circle));
        } else if (shape instanceof Rectangle) {
            Rectangle rectangle = (Rectangle) shape;
            return "老写法 Rectangle 面积=" + String.format("%.2f", area(rectangle));
        }
        return "老写法 未知形状";
    }

    /** 新写法：instanceof 模式匹配，判断通过后直接得到强类型变量，作用域只在 if 分支内 */
    private static String newStyleArea(Shape shape) {
        if (shape instanceof Circle circle) {
            return "新写法 Circle 面积=" + String.format("%.2f", area(circle));
        }
        return "新写法 未知形状";
    }

    private static void oldStyleInstanceof() {
        Shape circle = new Circle(2);
        System.out.println("  " + oldStyleArea(circle));
        System.out.println("  " + newStyleArea(circle));
        System.out.println("  好处：少一次强制转换，变量名和类型由编译器保证，重构时不会漏改");
    }

    /** 给 Shape 加扩展方法要写在哪：直接在 record 里加 area() 也可以，这里用静态方法演示 switch 用法 */
    private static double area(Shape shape) {
        return switch (shape) {
            case Circle(double r) -> Math.PI * r * r;
            case Rectangle(double w, double h) -> w * h;
            case Triangle(double a, double b, double c) -> {
                // 三角形用海伦公式，顺便演示 case 可以带代码块
                double p = (a + b + c) / 2;
                yield Math.sqrt(p * (p - a) * (p - b) * (p - c));
            }
        };
    }

    private static void switchPattern() {
        java.util.List<Shape> shapes = java.util.List.of(new Circle(1), new Rectangle(2, 3), new Triangle(3, 4, 5));
        shapes.forEach(s -> System.out.println("  " + s + " 面积=" + String.format("%.2f", area(s))));
        System.out.println("  注意：没有 default，也没有强制转换，编译器靠 sealed 知道三种情况已经覆盖");
        System.out.println("  与 JS 对照：JS 的 switch 只能比对值，做不了「类型 + 结构」匹配；");
        System.out.println("  最接近的 TS 是 discriminated union + switch (x.kind)，Java 这里是编译器帮你解构。");
    }

    /** 守卫条件 when：同一类型还要再分情况时用，放在箭头前面 */
    private static String classify(Rectangle rectangle) {
        return switch (rectangle) {
            case Rectangle(double w, double h) when w == h -> "正方形（" + w + "x" + h + "）";
            case Rectangle(double w, double h) when w > h -> "横向长方形（" + w + "x" + h + "）";
            case Rectangle(double w, double h) -> "纵向长方形（" + w + "x" + h + "）";
        };
    }

    private static void guardCondition() {
        System.out.println("  " + classify(new Rectangle(2, 2)));
        System.out.println("  " + classify(new Rectangle(3, 1)));
        System.out.println("  " + classify(new Rectangle(1, 3)));
        System.out.println("  注意顺序：带 when 的分支先写，最后必须有一个不带 when 的兜底分支，");
        System.out.println("  因为编译器不会把 when 当成覆盖率的一部分（when 可能永远不成立）。");
    }

    /** 嵌套解构：一个 case 直接把「订单 -> 客户 -> 地址 -> 城市」全拆开 */
    private static String cityOf(Order order) {
        return switch (order) {
            // 三层解构：Order 拆出 id 与 Customer，Customer 再拆出 name 与 Address，Address 再拆出 city
            case Order(long id, Customer(String name, Address(String city))) when city != null ->
                    "订单 " + id + " 的客户 " + name + " 所在城市：" + city;
            // 地址为 null 时上面的嵌套解构「不匹配」（不是抛 NPE），所以这里必须兜底
            default -> "订单信息不完整：客户或地址为 null，嵌套解构匹配失败";
        };
    }

    private static void nestedDeconstruction() {
        System.out.println("  " + cityOf(new Order(1001L, new Customer("张三", new Address("杭州")))));
        System.out.println("  " + cityOf(new Order(1002L, new Customer("李四", new Address("上海")))));
        System.out.println("  " + cityOf(new Order(1003L, new Customer("王五", null))));
        System.out.println("  注意：嵌套 record 解构遇到 null 组件是「不匹配」而不是抛 NPE，所以可以安全兜底");
        System.out.println("  多层解构一次写完，比 map().map().orElse() 或少写两层 getter 更直观");
        System.out.println("  这里用 default 兜底是因为解构带 when 守卫、不是 total 模式；");
        System.out.println("  而 area(Shape) 那种「sealed + 每种类型一个 total 模式」才不需要 default。");
    }

    private static void exhaustiveness() {
        // 穷尽性的价值：以后给 Shape 加一个 Pentagon，这里所有 switch 立刻编译失败，
        // 逼你补齐逻辑——这就是「用编译器代替测试」的思路。
        System.out.println("  当前 Shape 的实现：" + java.util.Arrays.toString(Shape.class.getPermittedSubclasses()));
        System.out.println("  Shape.class.getPermittedSubclasses() 是运行时可读的，框架可以据此做序列化/校验");

        // null 的坑：switch 模式匹配遇到 null 会直接抛 NullPointerException，不会走任何分支
        try {
            area((Shape) null);
        } catch (NullPointerException e) {
            System.out.println("  area(null) 抛 NullPointerException：模式匹配不匹配 null");
        }

        // 需要处理 null 就显式写 case null（JDK 21 支持），把它当成一个普通分支对待
        System.out.println("  describe(null) = " + describe(null));
        System.out.println("  describe(Circle) = " + describe(new Circle(2)));
    }

    private static String describe(Shape shape) {
        return switch (shape) {
            case null -> "空形状";
            case Circle(double r) when r <= 0 -> "半径非法的圆";
            case Circle(double r) -> "半径 " + r + " 的圆";
            case Rectangle(double w, double h) -> "边长 " + w + "x" + h + " 的矩形";
            case Triangle(double a, double b, double c) -> "三边 " + a + "/" + b + "/" + c + " 的三角形";
        };
    }

    /** record 内部的派生方法，供老写法演示使用 */
    private static double area(Circle circle) {
        return Math.PI * circle.radius() * circle.radius();
    }

    private static double area(Rectangle rectangle) {
        return rectangle.width() * rectangle.height();
    }
}
