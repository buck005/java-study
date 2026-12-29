package com.javastudy.stage05.record;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 【本节目标】
 * 1. 会定义 record，理解编译器自动生成了什么：全参构造器、访问器、equals/hashCode/toString。
 * 2. 会用紧凑构造器（compact constructor）做参数校验与防御性拷贝。
 * 3. 会让 record 实现接口，从而参与多态与模式匹配。
 * 4. 能对比 record 与手写 DTO，知道 record 不适合什么场景。
 * 5. 会把 record 当作 Stream 的临时载体（分组统计的中间结构）。
 *
 * 【阅读顺序】
 * basicRecord -> compactConstructor -> implementInterface -> compareWithDto -> mutableWarning -> recordInStream
 *
 * 【观察点】
 * - record 的字段是 private final，只有 x() 访问器，没有 getX()、没有 setter。
 * - record 自动生成的 equals 是按「所有组件」逐个比较，不再是引用比较。
 * - 与 TS 的对照：record 更像 `interface Point { x: number; y: number }` + 自动生成的构造函数与结构相等，
 *   但 Java 的 record 是**名义类型**，只有声明成同一个 record 才算同类型。
 */
public class RecordDemo {

    /** 最基础的 record：一行顶过去几十行 DTO */
    record Point(int x, int y) {
    }

    /** 带校验的 record：紧凑构造器不写参数列表，参数校验完自动赋值给字段 */
    record Range(int start, int end) {

        Range {
            if (start > end) {
                // 在这里抛异常，比让非法对象流到业务层再出错好得多
                throw new IllegalArgumentException("start 不能大于 end：start=" + start + ", end=" + end);
            }
        }

        /** 可以额外加方法，包括派生属性（不是字段，每次调用重新算） */
        int length() {
            return end - start;
        }

        /** 可以加静态工厂方法，语义比 new 更清楚 */
        static Range of(int start, int end) {
            return new Range(start, end);
        }
    }

    /** 供实现接口演示用 */
    interface Shape {
        double area();

        default String describe() {
            return getClass().getSimpleName() + " 面积=" + String.format("%.2f", area());
        }
    }

    record Circle(double radius) implements Shape {
        @Override
        public double area() {
            return Math.PI * radius * radius;
        }
    }

    record Square(double side) implements Shape {
        @Override
        public double area() {
            return side * side;
        }
    }

    /** 对照用的「传统 DTO」：仅仅为了存两个 int，就要写这么多 */
    static final class OldPoint {
        private final int x;
        private final int y;

        OldPoint(int x, int y) {
            this.x = x;
            this.y = y;
        }

        int getX() {
            return x;
        }

        int getY() {
            return y;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof OldPoint)) {
                return false;
            }
            OldPoint other = (OldPoint) o;
            return x == other.x && y == other.y;
        }

        @Override
        public int hashCode() {
            return Objects.hash(x, y);
        }

        @Override
        public String toString() {
            return "OldPoint{x=" + x + ", y=" + y + "}";
        }
    }

    public static void run() {
        System.out.println("[1] 基础 record");
        basicRecord();
        System.out.println("[2] 紧凑构造器做校验");
        compactConstructor();
        System.out.println("[3] record 实现接口");
        implementInterface();
        System.out.println("[4] record 与普通 DTO 对比");
        compareWithDto();
        System.out.println("[5] 可变场景的坑");
        mutableWarning();
        System.out.println("[6] record 作为 Stream 的临时载体");
        recordInStream();
    }

    private static void basicRecord() {
        Point p = new Point(1, 2);
        System.out.println("  new Point(1, 2) -> " + p);
        System.out.println("  访问器 x()=" + p.x() + ", y()=" + p.y() + "（注意不是 getX()）");
        System.out.println("  自动生成的 equals：" + p.equals(new Point(1, 2)) + "（内容相同即相等，不是引用比较）");
        System.out.println("   hashCode 相同：" + (p.hashCode() == new Point(1, 2).hashCode()));
        System.out.println("  可以当 HashMap 的 key：" + Map.of(p, "原点附近"));

        // 编译器实际生成的内容（心里要有数）：
        // 1) private final 字段；2) 全参构造器；3) 同名访问器；4) equals/hashCode/toString；
        // 5) 继承 java.lang.Record（所以 record 不能再 extends 别的类）；
        // 6) 类是 final 的（不能被继承），字段不可变。
    }

    private static void compactConstructor() {
        Range range = Range.of(3, 8);
        System.out.println("  Range.of(3, 8) -> " + range + "，length()=" + range.length());
        try {
            new Range(10, 1);
        } catch (IllegalArgumentException e) {
            System.out.println("  非法参数被拦住：" + e.getMessage());
        }
        // 紧凑构造器的三个要点：
        // 1) 不写形参列表，形参自动就是各个组件；
        // 2) 最后一行不用写 this.start = start，编译器自动补；
        // 3) 可以在里面重新赋值形参来做规整化（比如去空格、防御性拷贝）。
    }

    private static void implementInterface() {
        List<Shape> shapes = List.of(new Circle(1), new Square(2));
        shapes.forEach(s -> System.out.println("  " + s.describe()));
        // record 实现接口后就能放进同一个集合、参与多态，
        // 再配上 sealed 接口就可以让 switch 做穷尽性检查（见 PatternMatchingDemo）。
    }

    private static void compareWithDto() {
        Point recordPoint = new Point(1, 2);
        OldPoint oldPoint = new OldPoint(1, 2);
        System.out.println("  record：" + recordPoint + "，普通 DTO：" + oldPoint);
        System.out.println("  两者 equals 都能比值，但普通 DTO 的 equals/hashCode/toString 要你手写且容易漏");
        System.out.println("  record 的优势：不可变、语义即数据、代码量少、toString 可读、默认按值比较");

        // 什么时候仍要用普通类：
        // 1) 需要可变对象（框架通过 setter 注入，如 MyBatis/JPA 的实体）；
        // 2) 需要继承（record 不能被继承，也不能 extends 别的类）；
        // 3) 需要很多可选字段、需要 Builder 模式；
        // 4) 需要无参构造器 + 渐进式赋值（序列化框架常用）。
    }

    /** 演示 record 组件的「浅不可变」问题 */
    record Team(String name, List<String> members) {

        Team {
            // members 是引用，record 只保证引用不变，不保证它指向的 List 不被改。
            // 所以必须防御性拷贝，否则外部还能通过原来的 List 改掉内部数据。
            members = List.copyOf(members);
        }
    }

    private static void mutableWarning() {
        List<String> raw = new java.util.ArrayList<>(List.of("张三"));
        Team team = new Team("研发一组", raw);
        raw.add("李四");
        System.out.println("  外部 List 追加后，record 内部：" + team.members() + "（copyOf 挡住了外部修改）");
        try {
            team.members().add("王五");
        } catch (UnsupportedOperationException e) {
            System.out.println("  试图修改 record 内部集合：" + e.getClass().getSimpleName());
        }

        // 关键结论：record 的不可变是「字段引用不可变」，如果组件是可变对象（List/数组/Date），
        // 必须在紧凑构造器里做拷贝。record 不适合「需要频繁修改状态」的场景，
        // 那种场景请用普通类 + setter，或者返回新对象（函数式风格）。
    }

    /** 用 record 做分组统计的载体：比 Map<String, Map<String, Object>> 强类型得多 */
    record SalaryStat(String dept, int total, double average) {
    }

    record Employee(String name, String dept, int salary) {
    }

    private static void recordInStream() {
        List<Employee> employees = Arrays.asList(
                new Employee("张三", "研发", 30000),
                new Employee("李四", "研发", 26000),
                new Employee("王五", "产品", 22000),
                new Employee("赵六", "产品", 24000)
        );

        List<SalaryStat> stats = employees.stream()
                .collect(Collectors.groupingBy(Employee::dept))
                .entrySet().stream()
                .map(e -> new SalaryStat(
                        e.getKey(),
                        e.getValue().stream().mapToInt(Employee::salary).sum(),
                        e.getValue().stream().mapToInt(Employee::salary).average().orElse(0)))
                .sorted((a, b) -> Double.compare(b.average(), a.average()))
                .toList();

        stats.forEach(s -> System.out.println("  " + s));
        // 用 record 替代 Map<String,Object> 做中间结构，好处：
        // 1) 字段有名字、有类型，IDE 能补全，编译期能查错；
        // 2) 不需要再做类型转换；
        // 3) 天然不可变，适合在流水线里传递。
    }
}
