package com.javastudy.stage01.basics;

/**
 * 【本节目标】
 * 1. 掌握 if/else、switch（含穿透）、switch 表达式（-> 与 yield）、for/while/do-while 的写法差异。
 * 2. 会用 break / continue / 带标签的 break 控制嵌套循环，并知道标签为什么在 Java 里还有存在价值。
 * 3. 理解「Java 的条件必须是 boolean」「switch 表达式必须穷尽所有分支」这两条硬约束。
 *
 * 【阅读顺序】
 * demoIfElse -> demoClassicSwitch -> demoSwitchExpression -> demoLoops -> demoBreakContinue -> demoLabeledBreak。
 *
 * 【观察点】
 * - switch 缺少 break 时的「穿透」输出（case "B" 会顺带打印 case "C" 的内容）。
 * - 箭头形式的 switch 不穿透，多行分支用 yield 返回结果。
 * - do-while 即使条件一开始就不成立，循环体也会执行一次。
 * - 带标签的 break 是怎么一次性跳出两层循环的。
 */
public class FlowControlDemo {

    public static void run() {
        demoIfElse();
        demoClassicSwitch();
        demoSwitchExpression();
        demoLoops();
        demoBreakContinue();
        demoLabeledBreak();
    }

    private static void demoIfElse() {
        int score = 76;

        // Java 的 if 只接受 boolean：if (score)、if (1)、if ("") 全部编译报错。
        // JS 里靠「真值/假值」偷懒的写法（如 if (list.length)）在 Java 里要写成显式比较。
        if (score >= 90) {
            System.out.println("成绩 " + score + " -> 优秀");
        } else if (score >= 80) {
            System.out.println("成绩 " + score + " -> 良好");
        } else if (score >= 60) {
            System.out.println("成绩 " + score + " -> 及格");
        } else {
            System.out.println("成绩 " + score + " -> 不及格");
        }

        // 边界值最容易写错，写条件时优先用「区间小到大的顺序」或「提前 return」避免遗漏
        boolean pass = score >= 60;
        System.out.println("是否及格：" + pass + "（表达式的结果就是 boolean，可以直接存变量）");

        // 提前 return 的写法叫「卫语句」，比层层嵌套 if 好读得多，后面 MethodDemo 里会大量使用
        printLevelByGuard(score);
    }

    private static void printLevelByGuard(int score) {
        if (score < 0) {
            System.out.println("非法分数（卫语句提前返回）");
            return;
        }
        if (score < 60) {
            System.out.println("卫语句判定：不及格");
            return;
        }
        System.out.println("卫语句判定：及格及以上");
    }

    private static void demoClassicSwitch() {
        String level = "B";

        // 经典 switch 支持的类型：byte/short/char/int、对应包装类、String、枚举。
        // 不支持 long、float、double（和 JS 的 switch 可以比任意值不同）。
        switch (level) {
            case "S":
            case "A":
                System.out.println("优秀");
                break;
            case "B":
                // 这里故意不写 break，演示「穿透」：会继续执行下一个 case 的语句
                System.out.println("良好（没有 break，会继续往下穿透）");
            case "C":
                System.out.println("及格");
                break; // 没有 break 就会一直执行到 default
            default:
                System.out.println("未知等级");
        }

        // 穿透偶尔是「故意」的，比如把多个 case 合并处理；但多数漏写 break 都是 bug
        System.out.println("提示：String 的 switch 内部用 equals 比较，传 null 会直接 NPE。");
        String nullLevel = null;
        try {
            switch (nullLevel) {
                case "A":
                    System.out.println("A");
                    break;
                default:
                    System.out.println("default");
            }
        } catch (NullPointerException e) {
            System.out.println("switch(null) 抛出了 NullPointerException（JS 的 switch 不会）");
        }
    }

    private static void demoSwitchExpression() {
        int month = 2;

        // switch 表达式（JDK 14+ 正式）：用 -> 写分支，本身有值，不需要 break，不会穿透。
        // 编译器还会检查「穷尽性」：漏了分支会直接编译报错，这比运行时才发现问题安全得多。
        int days = switch (month) {
            case 1, 3, 5, 7, 8, 10, 12 -> 31;
            case 4, 6, 9, 11 -> 30;
            case 2 -> {
                int year = 2024;
                boolean leap = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0;
                // 多行分支要用 yield 把值「交出去」，不能用 return（return 是退出整个方法）
                yield leap ? 29 : 28;
            }
            default -> throw new IllegalArgumentException("非法月份：" + month);
        };
        System.out.println(month + " 月有 " + days + " 天");

        // 分类场景里 switch 表达式比一串 if 更清晰
        String season = switch (month) {
            case 3, 4, 5 -> "春";
            case 6, 7, 8 -> "夏";
            case 9, 10, 11 -> "秋";
            case 12, 1, 2 -> "冬";
            default -> "未知";
        };
        System.out.println(month + " 月属于 " + season + " 季");

        // 也可以直接当语句用，只为了「分派逻辑」
        int code = 404;
        switch (code) {
            case 200 -> System.out.println("成功");
            case 404 -> System.out.println("找不到资源（箭头形式，不需要 break）");
            default -> System.out.println("其他状态码：" + code);
        }
    }

    private static void demoLoops() {
        // for：适合已知次数，三段式和 JS 完全一样
        int sum = 0;
        for (int i = 1; i <= 5; i++) {
            sum += i;
        }
        System.out.println("1..5 求和 = " + sum);

        // while：适合次数未知、靠条件退出的场景
        int countdown = 3;
        while (countdown > 0) {
            System.out.println("while 倒数：" + countdown);
            countdown--;
        }

        // do-while：先执行再判断，至少执行一次（用来做「至少尝试一次」的逻辑）
        int attempts = 0;
        do {
            attempts++;
            System.out.println("do-while 第 " + attempts + " 次尝试（即使条件一开始就不成立，也会执行一次）");
        } while (attempts < 0);

        // 增强 for（for-each）：只读遍历数组或集合，拿不到下标
        int[] scores = {90, 85, 60};
        for (int score : scores) {
            System.out.println("增强 for 遍历得分：" + score);
        }

        // 不要用浮点做循环判断：0.1 累加永远不等于 1.0，会变成死循环
        // for (double d = 0; d != 1.0; d += 0.1) { ... }  // 千万不要这么写
        System.out.println("提醒：浮点数循环条件用 d != 1.0 会死循环，应改成 d < 1.0 或改用整数计数。");
    }

    private static void demoBreakContinue() {
        System.out.println("continue 只跳过本次循环，break 直接结束整个循环：");
        for (int i = 1; i <= 10; i++) {
            if (i % 2 != 0) {
                continue; // 奇数跳过，不打印
            }
            if (i > 8) {
                break; // 到 10 就提前结束
            }
            System.out.println("  偶数：" + i);
        }

        // while(true) + break 是「不确定循环次数」的常见写法，等价于 JS 的 while + break
        int n = 1;
        while (true) {
            n *= 2;
            if (n > 100) {
                System.out.println("while(true) 里 break：n 第一次超过 100 是 " + n);
                break;
            }
        }
    }

    private static void demoLabeledBreak() {
        // 标签（label）是 Java 少见的「goto 残留」，但处理嵌套循环时非常实用。
        // JS 也有同样的语法（outer: for (...) { break outer; }），两边是一致的。
        int target = 6;
        outer:
        for (int i = 1; i <= 5; i++) {
            for (int j = 1; j <= 5; j++) {
                if (i * j == target) {
                    System.out.println("找到 i=" + i + "，j=" + j + "，用带标签的 break 一次跳出两层循环");
                    break outer; // 不带标签的话只会跳出内层，外层还会继续转
                }
            }
        }

        // continue + 标签：跳过外层本次迭代，直接进入外层下一轮
        System.out.println("continue + 标签示例：");
        rowLoop:
        for (int i = 1; i <= 3; i++) {
            for (int j = 1; j <= 3; j++) {
                if (j == 2) {
                    continue rowLoop; // 跳过 i 这一行的剩余列
                }
                System.out.println("  i=" + i + "，j=" + j);
            }
        }
    }
}
