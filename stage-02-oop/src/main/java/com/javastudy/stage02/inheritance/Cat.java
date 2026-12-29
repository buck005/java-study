package com.javastudy.stage02.inheritance;

/**
 * 【本节目标】
 * 1. 再写一个 Animal 的子类，体会「同一套模板、不同实现」带来的复用。
 * 2. 观察子类如何用三元表达式、自己的状态字段让父类流程产生不同输出。
 * 3. 记住 Java 是单继承：Cat 只能 extends 一个类，但可以实现多个接口（下一节讲）。
 *
 * 【阅读顺序】
 * 构造器 -> speak -> move -> describe -> ignoreYou。
 *
 * 【观察点】
 * Cat 与 Dog 都没有重写 dailyRoutine()，但输出完全不同，这就是模板方法 + 多态的效果。
 */
public class Cat extends Animal {

    private final boolean indoor;

    public Cat(String name, boolean indoor) {
        super(name);
        this.indoor = indoor;
    }

    @Override
    public String speak() {
        return "喵";
    }

    @Override
    protected void move() {
        // 子类可以根据自己的状态决定行为细节，父类不需要知道这些字段
        System.out.println(getName() + (indoor ? " 在猫爬架上跳来跳去" : " 悄悄溜出了院子"));
    }

    @Override
    public String describe() {
        return super.describe() + "，室内猫=" + indoor + "（猫）";
    }

    public void ignoreYou() {
        System.out.println(getName() + " 扭头就走，完全不理你");
    }
}
