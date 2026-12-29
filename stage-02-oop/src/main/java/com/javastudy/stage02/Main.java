package com.javastudy.stage02;

import com.javastudy.stage02.account.Account;
import com.javastudy.stage02.account.EncapsulationDemo;
import com.javastudy.stage02.enums.EnumDemo;
import com.javastudy.stage02.inheritance.InheritanceDemo;
import com.javastudy.stage02.innerclass.InnerClassDemo;
import com.javastudy.stage02.objectmethod.EqualsHashCodeDemo;
import com.javastudy.stage02.polymorphism.PolymorphismDemo;
import com.javastudy.stage02.practice.Stage02Practice;
import com.javastudy.stage02.reflect.ReflectionDemo;

/**
 * 【本节目标】
 * 阶段 2 的唯一入口：按「封装 -> 继承 -> 多态 -> Object 方法 -> 枚举 -> 内部类 -> 反射 -> 练习」的顺序，
 * 把面向对象的七个核心机制各跑一遍，让你建立一张能指导写业务代码的 OOP 地图。
 *
 * 【阅读顺序】
 * 从上往下按「步骤」跑；每个步骤跑完回到对应包读注释；最后一步先自己写 TODO 再看参考答案。
 *
 * 【观察点】
 * - 步骤 2/3 里「同一行代码、不同输出」的地方，就是多态在起作用。
 * - 步骤 4 里 HashSet 去重失败的现象与原因。
 * - 步骤 7 里反射能调用私有方法，以及它的性能差距。
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("===== 步骤 1：封装（private 字段 + 校验 + 行为方法）=====");
        EncapsulationDemo.run();

        System.out.println();
        System.out.println("===== 步骤 2：继承（抽象类、重写、super、模板方法）=====");
        InheritanceDemo.run();

        System.out.println();
        System.out.println("===== 步骤 3：多态与接口（工厂 + 策略、default/static 方法）=====");
        PolymorphismDemo.run();

        System.out.println();
        System.out.println("===== 步骤 4：Object 方法（equals / hashCode / Integer 缓存）=====");
        EqualsHashCodeDemo.run();

        System.out.println();
        System.out.println("===== 步骤 5：枚举（字段与方法、switch、EnumMap / EnumSet）=====");
        EnumDemo.run();

        System.out.println();
        System.out.println("===== 步骤 6：内部类（成员/静态/局部/匿名 -> Lambda）=====");
        InnerClassDemo.run();

        System.out.println();
        System.out.println("===== 步骤 7：反射与注解（框架的地基）=====");
        ReflectionDemo.run();

        System.out.println();
        System.out.println("===== 步骤 8：动手任务参考答案 =====");
        System.out.println("提示：请先打开 practice/Stage02Practice.java，自己把 5 个 TODO 写完，再对照下面的输出。");

        System.out.println("--- 任务 1：接口 + 实现 + 工厂 ---");
        Stage02Practice.Answers.task1Factory();

        System.out.println("--- 任务 2：HashSet 去重 ---");
        Stage02Practice.Answers.task2HashSetDedup();

        System.out.println("--- 任务 3：枚举状态机 ---");
        Stage02Practice.Answers.task3EnumStateMachine();

        System.out.println("--- 任务 4：反射打印字段 ---");
        Stage02Practice.Answers.task4ReflectPrintFields(new Account("张三", 100.0));

        System.out.println("--- 任务 5：匿名内部类 Comparator ---");
        Stage02Practice.Answers.task5AnonymousComparator();

        System.out.println();
        System.out.println("===== 本节小结 =====");
        System.out.println("1. 封装：字段 private + 构造器校验 + 行为方法，让非法状态根本创建不出来。");
        System.out.println("2. 继承：extends 单继承，super 调父类，抽象类用模板方法固定流程、把变化点留给子类。");
        System.out.println("3. 多态：父类/接口引用 + 子类实现 = 动态绑定；工厂把「选哪个实现」收敛成一处，替代 if-else 链。");
        System.out.println("4. equals/hashCode 是契约：HashMap、HashSet 先比 hashCode 找桶再比 equals，只重写一个必然出错。");
        System.out.println("5. 枚举是类，能带字段和方法，switch 表达式能穷尽检查；EnumMap / EnumSet 是枚举专用集合。");
        System.out.println("6. 内部类四种形态各有用途，匿名内部类 + 函数式接口就是 Lambda 的前身。");
        System.out.println("7. 反射让框架能在运行时创建对象、调用私有方法、读注解，代价是性能与封装性。");

        System.out.println();
        System.out.println("===== 下一步该做什么 =====");
        System.out.println("1. 独立完成 practice/Stage02Practice.java 的 5 个 TODO，写不出来就回去读对应 Demo。");
        System.out.println("2. 回看 README.md 的自测题，尤其能讲清 equals/hashCode 契约与 Integer 缓存陷阱。");
        System.out.println("3. 进入阶段 3（stage-03-corelib）：集合、泛型、异常、IO 与 BigDecimal，把 OOP 用在真正的工具上。");
    }
}
