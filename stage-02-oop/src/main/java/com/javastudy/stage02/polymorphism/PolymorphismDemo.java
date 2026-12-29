package com.javastudy.stage02.polymorphism;

/**
 * 【本节目标】
 * 1. 对比「if-else 堆渠道」与「接口 + 工厂」两种写法，理解为什么后者可维护。
 * 2. 验证「面向接口编程」的效果：调用方只写 Payment，不出现 AlipayPayment / WechatPayment 这些具体类名。
 * 3. 亲眼看到新增一个实现（匿名内部类）后，调用方代码不需要任何修改。
 *
 * 【阅读顺序】
 * demoIfElseProblem -> demoFactoryAndStrategy -> demoDefaultAndStaticMethod -> demoAddImplementation。
 *
 * 【观察点】
 * - 工厂返回的是 Payment 接口，调用 pay / supportRefund 时执行的是具体实现。
 * - 最后新增 "unionpay" 渠道时，前面的 for 循环完全没有改动。
 */
public class PolymorphismDemo {

    public static void run() {
        demoIfElseProblem();
        demoFactoryAndStrategy();
        demoDefaultAndStaticMethod();
        demoAddImplementation();
    }

    private static void demoIfElseProblem() {
        System.out.println("--- 不用多态的写法（伪代码）---");
        System.out.println("  if (\"alipay\".equals(type)) { 支付宝下单 }");
        System.out.println("  else if (\"wechat\".equals(type)) { 微信下单 }");
        System.out.println("  else { 抛出不支持的渠道 }");
        System.out.println("问题一：每加一个渠道，都要回来改这个 if 链（改的是「已上线」的代码，风险高）。");
        System.out.println("问题二：同样的判断会散落在下单、退款、对账、报表等多个方法里，改一处漏一处。");
        System.out.println("问题三：单元测试没法只测某一个渠道，因为逻辑都缠在一起。");
        System.out.println("结论：if-else 不是错，只是「分派逻辑」应该收敛到工厂里，业务逻辑放进各自的实现类。");
    }

    private static void demoFactoryAndStrategy() {
        System.out.println("--- 接口 + 工厂的写法 ---");
        String[] codes = {"alipay", "wechat"};
        for (String code : codes) {
            // 注意这一行：调用方只认识 Payment 接口，完全不知道具体类是哪个
            Payment payment = PaymentFactory.of(code);
            Payment.PayResult result = payment.pay("ORDER-1001", 19_900);
            System.out.println(result);
        }

        // 工厂对未知渠道的兜底：快速失败（fail fast），并且错误信息里带可选值
        try {
            PaymentFactory.of("unionpay");
        } catch (IllegalArgumentException e) {
            System.out.println("工厂兜底：" + e.getMessage());
        }

        System.out.println("当前支持的渠道：" + PaymentFactory.supportedCodes());
    }

    private static void demoDefaultAndStaticMethod() {
        System.out.println("--- default 方法与 static 方法 ---");
        for (String code : PaymentFactory.supportedCodes()) {
            Payment payment = PaymentFactory.of(code);
            // channelName 与 supportRefund 都是接口的 default 方法，实现类可以选择重写
            System.out.println(payment.channelName()
                    + " 支持退款 = " + payment.supportRefund()
                    + "，金额展示 = " + Payment.formatAmount(19_900));
        }
        System.out.println("注意：formatAmount 是 static 方法，只能写成 Payment.formatAmount(...)，");
        System.out.println("不能用实现类实例去调（payment.formatAmount(...) 编译报错），这是接口静态方法与类静态方法的共同规则。");
    }

    private static void demoAddImplementation() {
        System.out.println("--- 运行时新增一种支付方式 ---");

        // 匿名内部类写法：临时实现接口，适合示例 / 测试，不需要单独建文件
        Payment unionPay = new Payment() {
            @Override
            public Payment.PayResult pay(String orderNo, long amountInCents) {
                return new Payment.PayResult("UnionPay", orderNo, amountInCents, true, "已跳转到银行卡支付页面");
            }

            @Override
            public String channelName() {
                return "银联";
            }
        };

        PaymentFactory.register("unionpay", unionPay);

        // 这里再跑一次和前面一模一样的调用代码，新渠道就生效了
        for (String code : new String[]{"alipay", "wechat", "unionpay"}) {
            Payment payment = PaymentFactory.of(code);
            System.out.println(payment.channelName() + " -> " + payment.pay("ORDER-1002", 5_000));
        }

        System.out.println("结论：调用方代码一行没改，新增渠道只需要「写实现 + 注册」。");
        System.out.println("这正是 Spring 里 @Autowired Map<String, Payment> 自动收集所有实现类的原理雏形（阶段 8 会看到）。");
    }
}
