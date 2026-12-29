package com.javastudy.stage08;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 阶段 8 的启动入口：一个 main 方法，就是整个 Web 应用。
 *
 * 【本节目标】
 * 1. 看懂 @SpringBootApplication 拆开到底是三个注解，各自解决什么问题。
 * 2. 明白"启动类必须放在包的根"这条约定背后的原因（组件扫描的起点）。
 * 3. 认识 @MapperScan / @EnableAsync / @EnableScheduling 这三种"开关型"注解。
 *
 * 【阅读顺序】
 * 本类（先建立整体地图）-> common/Result 与 GlobalExceptionHandler -> controller -> service -> mapper
 * -> config/WebMvcConfig 与 interceptor -> aop -> event/listener -> async/schedule。
 *
 * 【观察点】
 * - 整个工程没有任何 XML 配置、没有 web.xml、没有 Tomcat 安装包：
 *   因为 spring-boot-starter-web 里带了内嵌 Tomcat，SpringApplication.run 会在 main 线程里把它拉起来。
 * - 启动日志里那行 "Tomcat started on port 8080" 就是内嵌容器就绪的标志；
 *   紧接着 "Started Stage08Application in x.xxx seconds" 表示所有 Bean 创建完毕、可对外服务。
 * - 想换端口：命令行加 --server.port=9090，或改 application.yml，优先级 命令行 > yml。
 *
 * 对照前端：这个类约等于 Express 项目里的 app.js + index.js 合体：
 * const app = express(); app.use(...); app.listen(8080)，
 * 只不过中间件、路由、JSON 解析、错误处理都由 Boot 按约定自动装配好了。
 */
@SpringBootApplication
/*
 * ↑ 这一个注解 = 下面三个注解的组合（点进源码能看到它们仨）：
 *
 * 1) @SpringBootConfiguration
 *    = @Configuration，声明"本类是配置类"，可以往里写 @Bean 方法。
 *    它只是 @Configuration 的马甲，作用是让 Spring Boot 能找到"主配置类"。
 *
 * 2) @EnableAutoConfiguration
 *    = 自动配置开关，也是 Spring Boot 最核心的魔法。
 *    流程：读取所有 jar 里的 META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
 *    -> 拿到几百个 XxxAutoConfiguration 候选类 -> 用 @ConditionalOnClass / @ConditionalOnMissingBean /
 *    @ConditionalOnProperty 等条件注解过滤 -> 只把"当前 classpath 需要且用户没自定义"的配置类注册进容器。
 *    本例中真实生效的有：DataSourceAutoConfiguration（看到 H2 驱动就建数据源）、
 *    MybatisAutoConfiguration（看到 MyBatis 就建 SqlSessionFactory）、
 *    WebMvcAutoConfiguration（看到 servlet-api 就装配 DispatcherServlet 与静态资源映射）、
 *    JacksonAutoConfiguration（装配 ObjectMapper）……
 *    等价的手写代码：以前要在 XML 里一个个 <bean> 声明，或者写 @Configuration + @Import。
 *
 * 3) @ComponentScan
 *    从本类所在包（com.javastudy.stage08）开始，递归扫描所有子包，
 *    把带 @Component/@Service/@Controller/@Repository/@Configuration 的类注册成 Bean。
 *    ★ 所以启动类必须放在最外层包：放到 controller 子包里，service/mapper 就扫不到了。
 *
 * 额外说明：@SpringBootApplication 还带了 @EnableAutoConfiguration 的 exclude 属性，
 * 想临时关掉某个自动配置可以写 @SpringBootApplication(exclude = DataSourceAutoConfiguration.class)。
 */
@MapperScan("com.javastudy.stage08.mapper")
/*
 * ↑ MyBatis 专用开关：扫描指定包下的接口，为每个接口生成动态代理对象并注册成 Bean。
 * 等价于在每个 Mapper 接口上单独写 @Mapper —— 但接口多了就会写很多遍，所以工程里通常只留这一个。
 * 不加它的后果：注入 UserMapper 时启动报 "No qualifying bean of type UserMapper"。
 */
@EnableAsync
/*
 * ↑ 打开 @Async 支持：给标注了 @Async 的 Bean 套一层代理，方法调用时丢给线程池执行。
 * 本质是引入 AsyncAnnotationBeanPostProcessor（一个 BeanPostProcessor），
 * 它扫描到 @Async 就给该 Bean 创建代理，代理里把方法调用包装成线程池任务。
 * 不加它的后果：@Async 静默失效，方法还是同步跑在调用者线程上（不报错，最难查的那种坑）。
 */
@EnableScheduling
/*
 * ↑ 打开 @Scheduled 支持：注册 ScheduledAnnotationBeanPostProcessor，
 * 启动时把所有 @Scheduled 方法注册到 Spring 的 TaskScheduler（默认单线程）。
 * 不加它的后果：@Scheduled 方法永远不执行。
 */
public class Stage08Application {

    public static void main(String[] args) {
        // SpringApplication.run 做了三件事：
        // 1) 创建 ApplicationContext（默认是 ServletWebServerApplicationContext）
        // 2) 解析启动类上的注解，完成组件扫描 + 自动配置，实例化所有单例 Bean
        // 3) 启动内嵌 Tomcat 并阻塞主线程（所以 main 方法不会退出）
        SpringApplication.run(Stage08Application.class, args);
    }
}
