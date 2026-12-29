package com.javastudy.stage02.account;

/**
 * 【本节目标】
 * 1. 观察「private 字段 + 公开方法」如何把非法数据挡在对象之外（封装的实际价值）。
 * 2. 学会用构造器校验、行为方法校验、setter 校验三种入口共同守住业务规则。
 * 3. 理解为什么错误要用「抛异常」而不是打印日志后继续执行。
 *
 * 【阅读顺序】
 * demoConstructorValidation -> demoDepositAndWithdraw -> demoIllegalState -> demoToString。
 *
 * 【观察点】
 * - 每次非法操作都被拦下并打印出原因，余额始终 >= 0。
 * - 抛出的异常类型：参数错误 IllegalArgumentException，余额不足 IllegalStateException。
 * - 没有重写 toString 的对象打印出来是什么样子（对比 Account 类）。
 */
public class EncapsulationDemo {

    public static void run() {
        demoConstructorValidation();
        demoDepositAndWithdraw();
        demoIllegalState();
        demoToString();
    }

    private static void demoConstructorValidation() {
        System.out.println("--- 正常创建 ---");
        Account ok = new Account("张三", 100.0);
        System.out.println("创建成功：" + ok);

        // 封装的第一个价值：外部根本无法构造非法对象。
        // 如果字段是 public，下面这行就能编译通过（这里故意写成注释，因为它确实编译不过）：
        // ok.balance = -999;
        // 字段是 private，所以「绕过校验」这条路从语法上就被堵死了。

        System.out.println("--- 非法参数被构造器拦下 ---");
        try {
            new Account("", 10);
        } catch (IllegalArgumentException e) {
            System.out.println("空户名被拒绝：" + e.getMessage());
        }
        try {
            new Account("李四", -1);
        } catch (IllegalArgumentException e) {
            System.out.println("负余额被拒绝：" + e.getMessage());
        }

        // 与 JS 对比：JS 里 class 的 #private 字段也能做到，但很多人习惯直接挂属性；
        // Java 没有「动态加属性」这回事，字段必须在类里声明，天然逼迫你先设计结构。
        System.out.println("与 JS 对比：JS 靠约定或 #private，Java 靠访问修饰符 + 编译期检查。");
    }

    private static void demoDepositAndWithdraw() {
        System.out.println("--- 正常存取 ---");
        Account account = new Account("张三", 100.0);
        account.deposit(50);
        System.out.println("存款 50 -> " + account);
        account.withdraw(30);
        System.out.println("取款 30 -> " + account);

        System.out.println("--- 非法金额被拦下 ---");
        try {
            account.deposit(-5);
        } catch (IllegalArgumentException e) {
            System.out.println("负数存款被拒绝：" + e.getMessage());
        }
        try {
            account.deposit(0);
        } catch (IllegalArgumentException e) {
            System.out.println("零元存款被拒绝：" + e.getMessage());
        }
        try {
            account.withdraw(0);
        } catch (IllegalArgumentException e) {
            System.out.println("零元取款被拒绝：" + e.getMessage());
        }

        System.out.println("--- setter 同样有校验 ---");
        account.setBalance(0);
        System.out.println("setBalance(0) -> " + account);
        try {
            account.setBalance(-100);
        } catch (IllegalArgumentException e) {
            System.out.println("setBalance(-100) 被拒绝：" + e.getMessage());
        }
        System.out.println("结论：只要所有入口都校验，余额就不可能变成负数。");
    }

    private static void demoIllegalState() {
        Account account = new Account("王五", 50.0);
        try {
            account.withdraw(80);
        } catch (IllegalStateException e) {
            // 注意这里和上面的区别：金额本身是合法参数，是「当前状态不允许」这个操作，
            // 所以用 IllegalStateException 而不是 IllegalArgumentException。
            System.out.println("余额不足被拒绝（IllegalStateException）：" + e.getMessage());
        }
        System.out.println("失败后对象状态没有被破坏：" + account);

        // 为什么不建议「打印日志然后 return false」？
        // 因为调用方很容易忘记检查返回值，问题会被继续往下传，最后在一个完全无关的地方爆掉。
        // 抛异常是「强制调用方处理」，这是 Java 后端的主流风格（配合阶段 3 的全局异常处理）。
        System.out.println("风格提醒：校验失败先抛异常，由上层统一处理；返回 null / false 容易被忽略。");
    }

    private static void demoToString() {
        Account account = new Account("赵六", 12.5);
        System.out.println("重写过 toString：" + account);

        // 没有重写 toString 的普通对象，打印的是「类名@十六进制哈希」
        Object plain = new Object();
        System.out.println("没重写 toString：" + plain);
        System.out.println("自己实现的字符串拼接：" + "Account{owner='" + account.getOwner() + "', balance=" + account.getBalance() + "}");
        System.out.println("百分号格式化（阶段 3 详细讲）：" + String.format("户名=%s，余额=%.2f", account.getOwner(), account.getBalance()));
    }
}
