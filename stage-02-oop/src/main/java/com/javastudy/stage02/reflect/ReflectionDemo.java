package com.javastudy.stage02.reflect;

import com.javastudy.stage02.account.Account;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;

/**
 * 【本节目标】
 * 1. 掌握获取 Class 对象的三种方式，理解「一个类在 JVM 里只有一份 Class 对象」。
 * 2. 会用反射创建对象、调用方法（包括私有方法，靠 setAccessible）、读写字段、读取注解。
 * 3. 想清楚两件事：框架为什么离不开反射？反射的代价是什么（性能、破坏封装、编译期检查失效）？
 *
 * 【阅读顺序】
 * demoGetClass -> demoNewInstance -> demoPrivateAccess -> demoReadAnnotation -> demoCost。
 *
 * 【观察点】
 * - 三次获取的 Class 对象 == 比较都是 true。
 * - 不加 setAccessible(true) 调私有方法会抛 IllegalAccessException，加了就能调。
 * - 反射调用 10 万次的耗时明显高于直接调用（具体倍数看机器，重要的是数量级差异）。
 */
public class ReflectionDemo {

    public static void run() {
        demoGetClass();
        demoNewInstance();
        demoPrivateAccess();
        demoReadAnnotation();
        demoCost();
    }

    private static void demoGetClass() {
        System.out.println("--- 获取 Class 对象的三种方式 ---");

        // 方式一：类名.class，编译期就能确定，性能最好（不触发类初始化以外的额外开销）
        Class<?> c1 = Account.class;
        // 方式二：实例.getClass()，运行期从对象反查
        Class<?> c2 = new Account("张三", 10.0).getClass();

        // 方式三：Class.forName("全限定名")，字符串写在配置里时最常用（JDBC 驱动就是这么加载的）
        try {
            Class<?> c3 = Class.forName("com.javastudy.stage02.account.Account");
            System.out.println("c1 == c2 -> " + (c1 == c2) + "，c2 == c3 -> " + (c2 == c3));
            System.out.println("类名：" + c3.getName() + "，简单名：" + c3.getSimpleName());
            System.out.println("是否是接口：" + c3.isInterface() + "，是否是数组：" + c3.isArray());
            System.out.println("父类：" + c3.getSuperclass().getName());
            System.out.println("实现的接口：" + Arrays.toString(c3.getInterfaces()));
        } catch (ClassNotFoundException e) {
            System.out.println("类路径写错会抛 ClassNotFoundException：" + e.getMessage());
        }

        System.out.println("与 JS 对比：JS 有 typeof 和 constructor，但没有「反射 API」这一层；");
        System.out.println("           Java 的反射能做 JS 里 Object.getOwnPropertyNames 之类的事，但更彻底（能调用私有方法）。");
    }

    private static void demoNewInstance() {
        System.out.println("--- 反射创建对象并调用方法 ---");
        try {
            Class<?> clazz = Class.forName("com.javastudy.stage02.account.Account");

            // 拿到「两个参数的构造器」：必须按精确的参数类型匹配，double.class 不能写成 Integer.class
            Constructor<?> constructor = clazz.getDeclaredConstructor(String.class, double.class);
            Object account = constructor.newInstance("反射创建的用户", 88.0);
            System.out.println("反射创建的对象：" + account);

            // 调用公开方法：getMethod 只能找到 public 方法
            Method deposit = clazz.getMethod("deposit", double.class);
            deposit.invoke(account, 12.0);
            System.out.println("反射调用 deposit(12.0) 之后：" + account);

            Method getBalance = clazz.getMethod("getBalance");
            Object balance = getBalance.invoke(account);
            System.out.println("反射读取余额：" + balance + "（返回值统一是 Object，需要自己转型）");
        } catch (ReflectiveOperationException e) {
            // ReflectiveOperationException 是 ClassNotFound / NoSuchMethod / IllegalAccess 等的共同父类
            System.out.println("反射调用失败：" + e);
        }
    }

    private static void demoPrivateAccess() {
        System.out.println("--- 反射调用私有方法 ---");

        // UserVO 是一个「模拟的实体类」，字段都是 private，方法 secret() 也是 private
        Object vo = new UserVO();

        try {
            Method secret = UserVO.class.getDeclaredMethod("secret");

            // 第一步：不加 setAccessible(true)，Java 的访问检查会拦住
            try {
                secret.invoke(vo);
            } catch (IllegalAccessException e) {
                System.out.println("没有 setAccessible(true) 时调用私有方法：" + e.getClass().getSimpleName());
            }

            // 第二步：关闭访问检查后就能调用（这也是为什么反射「危险」）
            secret.setAccessible(true);
            Object result = secret.invoke(vo);
            System.out.println("setAccessible(true) 之后拿到私有方法返回值：" + result);

            // 私有字段同理
            Field username = UserVO.class.getDeclaredField("username");
            username.setAccessible(true);
            System.out.println("反射读私有字段 username：" + username.get(vo));
            username.set(vo, "李四");
            System.out.println("反射改私有字段之后：" + vo);

            System.out.println("提醒：JDK 9+ 的模块系统会限制跨模块的 setAccessible，普通业务代码不受影响，");
            System.out.println("      但这也是为什么一些老框架在新 JDK 上要加 --add-opens 参数。");
        } catch (ReflectiveOperationException e) {
            System.out.println("反射访问私有成员失败：" + e);
        }
    }

    private static void demoReadAnnotation() {
        System.out.println("--- 读取注解 ---");
        Object vo = new UserVO();

        System.out.println("字段上的注解（按 order 排序前）：");
        for (Field field : UserVO.class.getDeclaredFields()) {
            // 只有 @Retention(RUNTIME) 的注解才能在运行时读出来；SOURCE / CLASS 级别的读不到
            MyDoc doc = field.getAnnotation(MyDoc.class);
            if (doc == null) {
                continue; // 没贴注解的字段直接跳过
            }
            try {
                field.setAccessible(true);
                // static 字段要传 null，实例字段传对象
                Object value = field.get(Modifier.isStatic(field.getModifiers()) ? null : vo);
                System.out.println("  [" + doc.order() + "] " + field.getName()
                        + " = " + value
                        + "，说明：" + doc.value()
                        + "，作者：" + doc.author());
            } catch (IllegalAccessException e) {
                System.out.println("  读取字段 " + field.getName() + " 失败：" + e.getMessage());
            }
        }

        System.out.println("方法上的注解：");
        for (Method method : UserVO.class.getDeclaredMethods()) {
            MyDoc doc = method.getAnnotation(MyDoc.class);
            if (doc != null) {
                System.out.println("  方法 " + method.getName() + "() -> " + doc.value() + "（order=" + doc.order() + "）");
            }
        }

        System.out.println("现实世界：Spring 的 @Autowired / @RequestMapping、JUnit 的 @Test、MyBatis 的 @Select，");
        System.out.println("          全是「自定义注解 + 反射读取」这套组合，注解只是标记，反射才是执行者。");
    }

    private static void demoCost() {
        System.out.println("--- 反射的性能代价 ---");
        UserVO vo = new UserVO();
        int times = 100_000;

        // 直接调用：JIT 可以做内联优化，接近零开销
        long start = System.nanoTime();
        for (int i = 0; i < times; i++) {
            vo.displayName();
        }
        long directCost = System.nanoTime() - start;

        try {
            Method method = UserVO.class.getDeclaredMethod("displayName");
            method.setAccessible(true);

            // 反射调用：每次都要做参数数组封装、访问检查、返回值装箱
            long start2 = System.nanoTime();
            for (int i = 0; i < times; i++) {
                method.invoke(vo);
            }
            long reflectCost = System.nanoTime() - start2;

            System.out.println("直接调用 " + times + " 次：" + directCost / 1_000_000.0 + " ms");
            System.out.println("反射调用 " + times + " 次：" + reflectCost / 1_000_000.0 + " ms");
            String ratio = directCost == 0 ? "无法计算（直接调用快到测不准）" : String.valueOf(reflectCost / directCost);
            System.out.println("倍数约 " + ratio);
        } catch (ReflectiveOperationException e) {
            System.out.println("反射调用失败：" + e);
        }

        System.out.println("代价总结：");
        System.out.println("  1. 性能：比直接调用慢（尤其早期 JDK），所以框架会把 Method 缓存起来，不会每次都 getDeclaredMethod。");
        System.out.println("  2. 安全：setAccessible 能突破 private，破坏封装，也让代码审计变难。");
        System.out.println("  3. 可维护性：编译期检查失效，方法名写错只能在运行时才发现。");
        System.out.println("结论：业务代码不要用反射；框架、序列化、ORM、测试工具不得不用它。");
    }

    /**
     * 用来演示反射的示例类（嵌套在这里是为了让示例自包含）。
     */
    static class UserVO {

        @MyDoc(value = "用户主键", author = "阶段2示例", order = 1)
        private Long id = 1001L;

        @MyDoc(value = "用户名", order = 2)
        private String username = "张三";

        private boolean enabled = true;

        @MyDoc(value = "返回展示名称", order = 3)
        public String displayName() {
            return username + "(" + id + ")";
        }

        private String secret() {
            return "这是私有方法的返回值，用户是 " + username;
        }

        @Override
        public String toString() {
            return "UserVO{id=" + id + ", username='" + username + "', enabled=" + enabled + "}";
        }
    }
}
