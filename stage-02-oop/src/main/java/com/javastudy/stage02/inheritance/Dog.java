package com.javastudy.stage02.inheritance;

/**
 * 【本节目标】
 * 1. 掌握 extends 的写法与 super 的两种用途（调用父类构造器、调用父类方法）。
 * 2. 理解 @Override 不是可有可无的装饰：它让编译器帮你检查「是否真的重写了父类方法」。
 * 3. 看到子类如何在父类模板之上扩展自己的行为（新增字段、新增方法）。
 *
 * 【阅读顺序】
 * 构造器（注意 super 必须在第一行）-> speak/move 实现 -> describe 里调用 super.describe() -> fetchBall。
 *
 * 【观察点】
 * describe() 里用 super.describe() 复用父类结果再追加内容，而不是把父类的字符串重抄一遍。
 */
public class Dog extends Animal {

    // 子类可以有自己的字段，父类看不到
    private final String breed;

    public Dog(String name, String breed) {
        // super(name) 必须在构造器第一行：父类的字段必须先初始化，子类才能用到它们。
        // 如果父类没有无参构造器，子类也不显式调用 super(...)，编译直接报错。
        super(name);
        this.breed = breed;
    }

    public String getBreed() {
        return breed;
    }

    /**
     * 实现父类的抽象方法。@Override 是编译期检查：如果方法名或参数写错（比如写成 speek），
     * 没加注解时编译器会以为你新增了一个方法，静默通过；加了注解立刻报错。所以务必都加。
     */
    @Override
    public String speak() {
        return "汪汪";
    }

    @Override
    protected void move() {
        System.out.println(getName() + " 四条腿跑过去（品种：" + breed + "）");
    }

    /**
     * 重写普通方法：先用 super 拿到父类的描述，再补上子类特有的信息。
     * 这比把父类逻辑复制一份更好维护 —— 父类逻辑以后改了，这里自动跟着变。
     */
    @Override
    public String describe() {
        return super.describe() + "，品种=" + breed + "（犬）";
    }

    /**
     * 子类特有方法：父类引用（Animal 类型）拿不到这个方法，需要向下转型后才能调用。
     * 这正是「多态牺牲了子类特有方法」的代价，见 InheritanceDemo.demoDowncast()。
     */
    public void fetchBall() {
        System.out.println(getName() + " 兴奋地把球叼回来了");
    }
}
