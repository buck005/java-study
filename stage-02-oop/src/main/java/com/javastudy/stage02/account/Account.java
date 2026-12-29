package com.javastudy.stage02.account;

/**
 * 【本节目标】
 * 1. 用一个「账户」类演示封装：字段全部 private，只能通过方法访问，方法内做业务校验。
 * 2. 理解构造器的职责：创建对象时就把数据校验到位，避免出现「非法状态」的对象。
 * 3. 分清「数据方法（getter/setter）」与「行为方法（deposit/withdraw）」的取舍，知道哪种更不容易被误用。
 *
 * 【阅读顺序】
 * 先读字段与构造器，再看 getter，再看 deposit / withdraw（重点），最后看 setBalance 与 toString。
 *
 * 【观察点】
 * 余额永远不可能为负数：所有入口（构造器、deposit、withdraw、setBalance）都做了校验。
 * 校验失败抛的是哪种异常：参数错误用 IllegalArgumentException，状态冲突用 IllegalStateException。
 */
public class Account {

    // 封装的起点：字段一律 private，外部无法绕过校验直接改
    private final String owner;   // final：开户人创建后不允许修改，从语言层面表达「不可变」
    private double balance;       // 余额可以被业务方法修改，所以不是 final

    // 教学用 double；真实金额必须用 BigDecimal（阶段 3 会专门讲，0.1 + 0.2 != 0.3 会算出错误金额）
    public Account(String owner, double initialBalance) {
        // 构造器也要校验：如果这里不拦，可能出现「户名为空」「余额为负」的非法对象，
        // 后面每个方法都要防御，代码会越来越烂。这叫「把非法状态挡在门外」。
        if (owner == null || owner.isBlank()) {
            throw new IllegalArgumentException("户名不能为空");
        }
        if (initialBalance < 0) {
            throw new IllegalArgumentException("初始余额不能为负：" + initialBalance);
        }
        this.owner = owner;
        this.balance = initialBalance;
    }

    public String getOwner() {
        return owner;
    }

    public double getBalance() {
        return balance;
    }

    /**
     * 行为方法：存款。
     * 相比 setBalance，这种「表达业务意图」的方法更难被误用，也方便以后加日志、事件、限额等逻辑。
     */
    public void deposit(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("存款金额必须大于 0：" + amount);
        }
        this.balance += amount;
    }

    /**
     * 行为方法：取款。
     * 这里体现「业务规则放在对象内部」：余额不足是业务状态冲突，用 IllegalStateException 更贴切。
     */
    public void withdraw(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("取款金额必须大于 0：" + amount);
        }
        if (amount > balance) {
            throw new IllegalStateException("余额不足：当前 " + balance + "，尝试取出 " + amount);
        }
        this.balance -= amount;
    }

    /**
     * setter 也要校验，否则等于给外部开了一个绕过所有规则的「后门」。
     * 但要意识到：setBalance 这种「直接改数据」的方法，本质是把对象的内部状态暴露给了调用方，
     * 真实业务更推荐用 deposit / withdraw 这类行为方法。
     */
    public void setBalance(double balance) {
        if (balance < 0) {
            throw new IllegalArgumentException("余额不能为负：" + balance);
        }
        this.balance = balance;
    }

    /**
     * 重写 Object 的 toString：不重写的话打印出来是 Account@1b6d3586 这种「类名@哈希值」。
     * 日志、调试、断言几乎都依赖 toString，实体类建议都写上。
     */
    @Override
    public String toString() {
        return "Account{owner='" + owner + "', balance=" + balance + "}";
    }
}
