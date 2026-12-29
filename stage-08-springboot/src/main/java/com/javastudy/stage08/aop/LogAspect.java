package com.javastudy.stage08.aop;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.javastudy.stage08.annotation.LogExecution;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/**
 * 执行日志切面：给所有标了 @LogExecution 的方法自动打印"方法名 + 参数 + 耗时 + 返回值"。
 *
 * 【本节目标】
 * 1. 掌握 @Aspect + @Around + ProceedingJoinPoint 这套"环绕通知"写法。
 * 2. 理解 AOP 的本质是动态代理，以及 JDK 动态代理与 CGLIB 的区别。
 * 3. 想清楚"同类内部调用导致切面失效"的原因（和事务失效是同一个根因）。
 *
 * 【阅读顺序】
 * 类注解 -> around 方法 -> toJson 工具 -> 类尾的代理机制对比。
 *
 * 【观察点】
 * - ★ @Aspect 只是声明"这是切面类"，真正让切面生效的是 spring-boot-starter-aop 自动配置的
 *   @EnableAspectJAutoProxy（它注册了 AnnotationAwareAspectJAutoProxyCreator，
 *   一个 BeanPostProcessor，在 Bean 初始化后判断"这个 Bean 是否被某个切面命中"，命中就生成代理）。
 * - ★ @Around 的形参 ProceedingJoinPoint 是"连接点"：可以拿到目标方法、参数、目标对象，
 *   调用 proceed() 才会真正执行业务方法。它比 @Before/@AfterReturning 更强大，因为能：
 *   改参数、改返回值、捕获异常、控制是否执行、计时。
 * - ★ 必须 return proceed() 的返回值，并且用 try/finally 计时，
 *   否则 Controller 的返回值会变成 null（前端收到空 body），这是切面引入的最常见线上 bug。
 * - ★ 异常要原样 rethrow：一旦在切面里吞掉异常，全局异常处理器就收不到，
 *   前端会收到 200 + 空数据，比报错更难排查。
 * - ★ 序列化参数时一定要 try-catch：参数可能是 HttpServletRequest、InputStream、
 *   MultipartFile 这类 Jackson 序列化不了的对象，序列化失败不能让业务跟着挂掉。
 * - ★ 日志级别用 info：DEBUG 在生产环境通常被关掉，切面日志就形同虚设；
 *   但要注意"参数里可能有手机号/密码"，生产环境应做脱敏（本工程日志级别在 yml 里可调）。
 * - 注意：本类不标注 @Order，多个切面同时命中时的顺序不确定；
 *   需要固定顺序就加 @Order(1)，数字越小越靠外层（先进入、后退出）。
 */
@Aspect
@Component
public class LogAspect {

    private static final Logger log = LoggerFactory.getLogger(LogAspect.class);

    /** 单个参数序列化后的最大长度，防止把整个大 JSON 打进日志 */
    private static final int MAX_LOG_LENGTH = 500;

    private final ObjectMapper objectMapper;

    public LogAspect(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 环绕通知：拦截所有标注 @LogExecution 的方法。
     * <p>
     * 切入点表达式 "@annotation(全限定类名)" 表示"方法上有这个注解"。
     * 也可以写成 "@annotation(logExecution)" 并把注解作为方法参数接收（好处是直接拿到注解实例），
     * 但那种写法依赖编译时的参数名信息，本工程用"从 MethodSignature 反射取注解"更稳。
     */
    @Around("@annotation(com.javastudy.stage08.annotation.LogExecution)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        LogExecution annotation = method.getAnnotation(LogExecution.class);

        String methodName = signature.getDeclaringType().getSimpleName() + "#" + signature.getName();
        String desc = annotation == null || annotation.value().isEmpty() ? methodName : annotation.value();
        String args = toJson(joinPoint.getArgs());

        long start = System.nanoTime();
        try {
            // ★ 这一行是"放行"：真正调用目标方法。漏掉它，业务代码根本不会执行
            Object result = joinPoint.proceed();
            long costMs = (System.nanoTime() - start) / 1_000_000;
            log.info("[AOP] {} ({}) 成功, 耗时={}ms, 参数={}, 返回={}",
                    desc, methodName, costMs, args, toJson(result));
            return result;
        } catch (Throwable t) {
            long costMs = (System.nanoTime() - start) / 1_000_000;
            // 只记异常类型和消息，堆栈交给全局异常处理器统一打，避免同一异常打两遍
            log.warn("[AOP] {} ({}) 失败, 耗时={}ms, 参数={}, 异常={}: {}",
                    desc, methodName, costMs, args, t.getClass().getSimpleName(), t.getMessage());
            throw t;
        }
    }

    /**
     * 安全地转 JSON：失败就退化成 toString，绝不让日志影响主流程。
     */
    private String toJson(Object value) {
        if (value == null) {
            return "null";
        }
        try {
            String json = objectMapper.writeValueAsString(value);
            return json.length() > MAX_LOG_LENGTH ? json.substring(0, MAX_LOG_LENGTH) + "...(已截断)" : json;
        } catch (Exception e) {
            String fallback = String.valueOf(value);
            return fallback.length() > MAX_LOG_LENGTH ? fallback.substring(0, MAX_LOG_LENGTH) + "...(已截断)" : fallback;
        }
    }

    /*
     * ==================================================================================
     * 【扩展阅读】AOP 底层：JDK 动态代理 vs CGLIB
     *
     * JDK 动态代理
     *   - 要求目标类实现接口，生成的代理类实现同一接口（Proxy.newProxyInstance）。
     *   - 代理对象不能强转成目标实现类（会 ClassCastException），只能转成接口类型。
     *   - 优点：JDK 自带，无第三方依赖。
     *
     * CGLIB（Spring 已把它内联进 spring-core，无需额外依赖）
     *   - 通过继承目标类生成子类，覆写方法插入增强逻辑；所以目标类不能是 final，方法也不能是 final/private。
     *   - 能代理没有接口的类（本工程的 UserController 就有 @Validated，走了 CGLIB）。
     *
     * Spring Boot 2.x 起默认 proxyTargetClass = true，即"一律用 CGLIB"，避免"注入了实现类却拿到 JDK 代理"
     * 导致的类型转换失败。对应配置：spring.aop.proxy-target-class=true（默认值）。
     *
     * ★ 为什么"同类内部调用"会让切面/事务失效？
     *   外部调用 test() 时，调用方拿到的是代理对象 proxy，proxy 里插入增强再调用原始对象 target.test()；
     *   而 target.test() 内部写 this.other() 时，this 是原始对象 target，不经过 proxy，
     *   other() 上的 @LogExecution / @Transactional 自然完全不被执行。
     *   解法：① 把方法拆到另一个 Bean；② 注入自己（@Lazy）；③ AopContext.currentProxy()（需 exposeProxy=true）。
     * ==================================================================================
     */
}
