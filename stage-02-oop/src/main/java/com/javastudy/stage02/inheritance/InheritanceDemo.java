package com.javastudy.stage02.inheritance;

/**
 * 【本节目标】
 * 1. 跑通继承的基本用法：创建子类对象、调用继承来的方法、重写后的方法。
 * 2. 亲眼看到多态数组：Animal[] 里放不同子类，循环调用时各自执行自己的实现。
 * 3. 学会用 instanceof 判断并安全向下转型，理解为什么直接强转会抛 ClassCastException。
 *
 * 【阅读顺序】
 * demoInstantiate -> demoOverrideAndSuper -> demoPolymorphicArray -> demoDowncast。
 *
 * 【观察点】
 * - demoPolymorphicArray 里同一行代码 animal.dailyRoutine() 打印出不同的「叫」和「走」。
 * - demoDowncast 里错误强转抛出的 ClassCastException 信息。
 */
public class InheritanceDemo {

    public static void run() {
        demoInstantiate();
        demoOverrideAndSuper();
        demoPolymorphicArray();
        demoDowncast();
    }

    private static void demoInstantiate() {
        // 抽象类不能实例化，下面这行会编译失败，所以只写在注释里：
        // Animal animal = new Animal("无名");
        // 抽象类的意义是「规定契约 + 复用代码」，不是用来创建对象的。

        Dog dog = new Dog("大黄", "中华田园犬");
        Cat cat = new Cat("咪咪", true);

        System.out.println(dog.describe());
        System.out.println(cat.describe());

        // 继承来的方法（定义在 Animal 里的）可以直接用，不需要在子类重复实现
        System.out.println("继承来的 getName()：" + dog.getName() + "，初始体力 " + dog.getEnergy());

        // 所有类最终都继承自 Object（Java 的单根继承体系），所以 instanceof Object 恒为 true
        System.out.println("dog instanceof Object -> " + (dog instanceof Object));
        System.out.println("dog instanceof Animal -> " + (dog instanceof Animal) + "（子类 is-a 父类）");
        System.out.println("dog instanceof Dog -> " + (dog instanceof Dog));
        System.out.println("与 JS 对比：JS 用原型链，Java 用 class + 单继承；Java 没有多重继承，避免菱形问题。");
    }

    private static void demoOverrideAndSuper() {
        Dog dog = new Dog("大黄", "中华田园犬");

        // 子类重写了 describe()，调用时执行子类版本；子类版本内部又用 super.describe() 复用了父类结果
        System.out.println("重写后的 describe：" + dog.describe());

        // 用父类类型接收子类对象（向上转型），是自动的、安全的
        Animal animal = dog;
        System.out.println("向上转型后调用 describe：" + animal.describe() + "（仍然是子类实现，这叫动态绑定）");

        // 但父类类型看不到子类特有方法：
        // animal.fetchBall(); // 编译错误：Animal 类型没有 fetchBall()
        System.out.println("父类引用不能调用子类特有方法，想调用必须先向下转型。");
    }

    private static void demoPolymorphicArray() {
        // 多态数组：数组元素类型是父类，实际存放的是不同子类对象
        Animal[] zoo = {
                new Dog("大黄", "中华田园犬"),
                new Cat("咪咪", true),
                new Dog("旺财", "金毛")
        };

        for (Animal animal : zoo) {
            System.out.println("--- " + animal.describe() + " ---");
            // 这一行是本节的核心：同一行代码，执行结果取决于对象的真实类型
            animal.dailyRoutine();
        }

        // 好处：新增一种动物（比如 Bird）时，这个循环一行都不用改。
        // 这就是「面向父类/接口编程」带来的可扩展性 —— 阶段 2 后面讲接口时还会反复强调。
        System.out.println("结论：调用方只依赖 Animal，新增子类不需要改这段循环。");
    }

    private static void demoDowncast() {
        Animal animal = new Dog("大黄", "中华田园犬");

        // 向下转型前必须用 instanceof 判断，否则可能抛 ClassCastException
        if (animal instanceof Dog dog) {
            dog.fetchBall();
        }

        Animal another = new Cat("咪咪", true);
        if (another instanceof Dog) {
            System.out.println("不会进来：another 不是 Dog");
        } else {
            System.out.println("another 不是 Dog，instanceof 返回 false，安全地避免了强转异常");
        }

        // 错误示范：Animal -> Dog 的强转语法上合法（父类引用可能指向子类对象），
        // 但运行期发现真实类型是 Cat，于是抛 ClassCastException。
        try {
            Dog wrong = (Dog) another;
            System.out.println("不会执行到这里：" + wrong.describe());
        } catch (ClassCastException e) {
            System.out.println("强转失败抛 ClassCastException：" + e.getMessage());
        }

        // 注意：Dog 和 Cat 之间互相强转会直接编译报错（inconvertible types），
        // 因为它们没有任何继承关系，编译器能提前发现；有继承关系的强转只能等运行期检查。
        System.out.println("经验：向下转型 = 你放弃了多态，通常意味着设计上还有优化空间。");
    }
}
