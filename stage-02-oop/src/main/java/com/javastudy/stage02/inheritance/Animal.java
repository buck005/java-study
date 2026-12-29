package com.javastudy.stage02.inheritance;

/**
 * 【本节目标】
 * 1. 理解 abstract class 的定位：不能实例化，只能被继承，用来定义「一族对象的公共模板」。
 * 2. 学会「模板方法」模式：把不变的流程写在父类，把变化点留给抽象方法由子类实现。
 * 3. 分清 protected、private、public 在继承中的可见性差异。
 *
 * 【阅读顺序】
 * 先读字段与构造器 -> getter -> dailyRoutine（模板方法，重点）-> 抽象方法 -> describe（可被子类重写）。
 *
 * 【观察点】
 * dailyRoutine() 里调用 speak() / move() 时，执行的到底是父类还是子类的实现（运行时会打印子类的内容）。
 * 这就是「动态绑定」，也是多态的基础。
 */
public abstract class Animal {

    // private：子类也不能直接改，只能通过构造器或父类提供的 protected 方法，
    // 这样父类才能保证自己的状态始终合法（封装的延续）。
    private final String name;
    private int energy;

    protected Animal(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("动物名字不能为空");
        }
        this.name = name;
        this.energy = 100;
    }

    public String getName() {
        return name;
    }

    public int getEnergy() {
        return energy;
    }

    /**
     * 模板方法：定义「一天的活动流程」，步骤固定，但叫和走的具体行为由子类决定。
     * 用 final 修饰是刻意的：流程是父类定的，不允许子类改写顺序（这就是「模板」的含义）。
     */
    public final void dailyRoutine() {
        System.out.println("[" + name + "] 起床，体力=" + energy);
        // 这里调用抽象方法：编译期只知道 Animal 有 speak()，
        // 运行期才根据真实对象类型（Dog / Cat）决定执行哪个实现 —— 动态绑定（动态分派）。
        String sound = speak();
        System.out.println("[" + name + "] 叫了一声：" + sound);
        move();
        energy -= 10;
        System.out.println("[" + name + "] 活动结束，体力=" + energy);
    }

    /**
     * 抽象方法：只有签名没有方法体，子类必须实现，否则子类也得声明成 abstract。
     * 这就是「父类规定必须做什么，但不知道怎么做」的表达方式。
     */
    public abstract String speak();

    /**
     * protected：只允许子类和同包访问。子类需要实现它，但不该被外部直接调用，
     * 用 protected 比 public 更准确地表达「内部扩展点」。
     */
    protected abstract void move();

    /**
     * 普通方法：子类可以重写，也可以直接用父类实现。
     * 提供默认实现能减少子类的重复代码，但要注意「默认实现」很容易被子类忘记重写。
     */
    public String describe() {
        return "动物：" + name;
    }
}
