package com.javastudy.stage02.practice;

import com.javastudy.stage02.enums.OrderStatus;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 【本节目标】
 * 1. 用 5 道题把阶段 2 的六大主题（接口/工厂、equals/hashCode、枚举、反射、匿名内部类）各练一遍。
 * 2. 每题都先自己写 TODO，再对照文件末尾的 Answers 实现，重点看「设计选择」而不是语法。
 * 3. 体会一句话：面向对象的价值在于「把变化点收敛到一处」，工厂、枚举状态机、多态都是这个思路。
 *
 * 【阅读顺序】
 * 从上往下读 5 个 TODO 的注释（含提示），自己实现；完成后看「===== 参考答案 =====」里的 Answers 类。
 *
 * 【观察点】
 * Main 会调用 Answers 里的实现并打印结果，你可以用同样的输入调用自己的 TODO 版本对比输出。
 */
public class Stage02Practice {

    // ==================================================================
    // 任务区：先自己写，不要急着往下翻参考答案
    // ==================================================================

    // TODO 任务1：设计「接口 + 两个实现 + 工厂」
    //  提示：① 定义 Notifier 接口，方法 send(String to, String content) 返回 String（发送结果描述）；
    //        ② 写 EmailNotifier 与 SmsNotifier 两个实现；
    //        ③ 用 static Map<String, Notifier> 做工厂，提供 of(code) 方法，未知渠道抛 IllegalArgumentException；
    //  目标：调用方只依赖 Notifier 接口，新增渠道时调用方代码不变。
    public static void task1Factory() {
        // TODO 在这里实现
    }

    // TODO 任务2：让对象在 HashSet 里正确去重
    //  提示：先只重写 equals，观察 set.size() 是不是 2；再补上 hashCode（用 Objects.hash(x, y)），看是否变成 1。
    //  重点：解释「为什么只重写 equals 不够」——HashSet 先比 hashCode 找桶，再比 equals 定值。
    public static void task2HashSetDedup() {
        // TODO 在这里实现
    }

    // TODO 任务3：用枚举实现订单状态机
    //  提示：复用 OrderStatus.canTransitTo(next)，双重循环遍历「当前状态 -> 目标状态」的所有组合，
    //        打印允许的流转；再想想：如果规则写在 Service 的 if-else 里，新增状态要改几处？
    public static void task3EnumStateMachine() {
        // TODO 在这里实现
    }

    // TODO 任务4：用反射打印任意对象的「字段名 = 字段值」
    //  提示：getDeclaredFields() 拿到全部字段（含 private），必须 field.setAccessible(true) 才能读；
    //        static 字段调用 field.get(null)；IllegalAccessException 要 try/catch。
    //  进阶：顺便打印字段类型（field.getType().getSimpleName()）。
    public static void task4ReflectPrintFields(Object target) {
        // TODO 在这里实现
    }

    // TODO 任务5：用匿名内部类实现 Comparator 排序
    //  提示：new Comparator<String>() { public int compare(String a, String b) { ... } }，
    //        规则：先按长度升序，长度相同按字典序（a.compareTo(b)）。
    //        写完后用 Lambda 再写一遍，对比代码量；想想为什么 Comparator 能用 Lambda 而某些接口不行。
    public static void task5AnonymousComparator() {
        // TODO 在这里实现
    }

    // ==================================================================
    // ===== 参考答案 =====
    // 建议：自己写完一版再对照，重点看接口设计、边界处理与集合选择
    // ==================================================================
    public static final class Answers {

        private Answers() {
        }

        // ---------------- 任务 1：接口 + 实现 + 工厂 ----------------

        /**
         * 通知渠道的统一契约。返回值用 String 而不是 void，是为了让练习里能直接打印结果。
         */
        public interface Notifier {
            String send(String to, String content);

            /** default 方法给一个通用实现，实现类只在需要时才重写。 */
            default String channelName() {
                return getClass().getSimpleName();
            }
        }

        public static class EmailNotifier implements Notifier {
            @Override
            public String send(String to, String content) {
                return channelName() + " -> " + to + " 邮件已发送，正文长度 " + content.length();
            }

            @Override
            public String channelName() {
                return "邮件";
            }
        }

        public static class SmsNotifier implements Notifier {
            @Override
            public String send(String to, String content) {
                return channelName() + " -> " + to + " 短信已发送，正文长度 " + content.length();
            }

            @Override
            public String channelName() {
                return "短信";
            }
        }

        public static void task1Factory() {
            // 工厂用 Map 存「渠道码 -> 实现」，而不是 if-else 链
            Map<String, Notifier> registry = new HashMap<>();
            registry.put("email", new EmailNotifier());
            registry.put("sms", new SmsNotifier());

            for (String channel : new String[]{"email", "sms", "push"}) {
                Notifier notifier = registry.get(channel);
                if (notifier == null) {
                    System.out.println("不支持的渠道：" + channel + "，可选：" + registry.keySet());
                    continue;
                }
                System.out.println(notifier.send("13800000000", "您的订单已发货"));
            }
            System.out.println("新增渠道只要 registry.put(new XxxNotifier())，调用方依赖的是 Notifier 接口。");
        }

        // ---------------- 任务 2：HashSet 去重 ----------------

        public static class Point {
            private final int x;
            private final int y;

            public Point(int x, int y) {
                this.x = x;
                this.y = y;
            }

            @Override
            public boolean equals(Object o) {
                if (this == o) {
                    return true;
                }
                if (!(o instanceof Point other)) {
                    return false;
                }
                return x == other.x && y == other.y;
            }

            @Override
            public int hashCode() {
                return Objects.hash(x, y);
            }

            @Override
            public String toString() {
                return "(" + x + "," + y + ")";
            }
        }

        public static void task2HashSetDedup() {
            Set<Point> set = new HashSet<>();
            set.add(new Point(1, 2));
            set.add(new Point(1, 2));
            set.add(new Point(2, 1));

            System.out.println("HashSet 内容 = " + set + "，size = " + set.size() + "（期望 2）");
            System.out.println("contains(new Point(1,2)) -> " + set.contains(new Point(1, 2)) + "（期望 true）");
            System.out.println("原因：hashCode 决定落在哪个桶，equals 决定桶内是否重复，缺一不可。");
        }

        // ---------------- 任务 3：枚举状态机 ----------------

        public static void task3EnumStateMachine() {
            int allowed = 0;
            int denied = 0;
            for (OrderStatus from : OrderStatus.values()) {
                StringBuilder line = new StringBuilder(from.getDesc() + " -> ");
                for (OrderStatus to : OrderStatus.values()) {
                    if (from.canTransitTo(to)) {
                        line.append(to.getDesc()).append(' ');
                        allowed++;
                    } else {
                        denied++;
                    }
                }
                System.out.println(line);
            }
            System.out.println("允许的流转组合 " + allowed + " 个，禁止的组合（含流转到自己）" + denied + " 个");
            System.out.println("把规则写在枚举里：新增状态时 switch 表达式会编译报错，逼你补全规则，不会漏。");
        }

        // ---------------- 任务 4：反射打印字段 ----------------

        public static void task4ReflectPrintFields(Object target) {
            if (target == null) {
                System.out.println("目标对象为 null，无法反射");
                return;
            }
            Class<?> clazz = target.getClass();
            System.out.println("类 " + clazz.getName() + " 的字段：");
            for (Field field : clazz.getDeclaredFields()) {
                try {
                    // 私有字段必须先关闭访问检查
                    field.setAccessible(true);
                    boolean isStatic = Modifier.isStatic(field.getModifiers());
                    Object value = field.get(isStatic ? null : target);
                    System.out.println("  " + field.getType().getSimpleName() + " " + field.getName() + " = " + value);
                } catch (IllegalAccessException e) {
                    System.out.println("  " + field.getName() + " 读取失败：" + e.getMessage());
                }
            }
        }

        // ---------------- 任务 5：匿名内部类 vs Lambda ----------------

        public static void task5AnonymousComparator() {
            List<String> words = new ArrayList<>(Arrays.asList("java", "js", "typescript", "go"));

            // 匿名内部类：能看到 implements 的完整形状，适合「需要重写多个方法」的场景
            words.sort(new Comparator<String>() {
                @Override
                public int compare(String a, String b) {
                    int byLength = Integer.compare(a.length(), b.length());
                    return byLength != 0 ? byLength : a.compareTo(b);
                }
            });
            System.out.println("匿名内部类排序：" + words);

            List<String> sameWords = new ArrayList<>(Arrays.asList("java", "js", "typescript", "go"));

            // Lambda + 方法引用：Comparator 是函数式接口（只有一个抽象方法 compare），所以可以这样简写
            // 这里显式写出 <String> 类型见证，避免链式调用时泛型推断的歧义
            sameWords.sort(Comparator.<String>comparingInt(String::length)
                    .thenComparing(Comparator.<String>naturalOrder()));
            System.out.println("Lambda 等价写法：" + sameWords);

            System.out.println("区别：Lambda 不能有自己的字段、不能重写多个方法，也拿不到 this 指向自己；");
            System.out.println("      匿名类可以。Comparator 只有一个抽象方法，所以正好能被 Lambda 替代。");
        }
    }
}
