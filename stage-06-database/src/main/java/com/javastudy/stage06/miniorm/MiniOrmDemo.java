package com.javastudy.stage06.miniorm;

import com.javastudy.stage06.miniorm.entity.User;

/**
 * 【本节目标】
 * 跑通「注解 + 反射」的迷你 ORM：保存、按 id 查询、更新，全程不需要数据库。
 *
 * 【阅读顺序】
 * save 三条数据 -> 观察生成的 INSERT -> findById 看生成的 SELECT 与反射赋值
 * -> update 后再次 findById 验证 -> 看最后的原理总结
 *
 * 【观察点】
 * - 每一次操作都打印了生成的 SQL，这些 SQL 的每一部分都来自注解或反射。
 * - 查询返回的是「新 new 出来的对象」，不是原来那个对象：真实 JDBC 也是从结果集重建。
 * - 更新一个不存在的 id 时返回 false，对应真实环境 affected rows = 0。
 */
public class MiniOrmDemo {

    public static void run() {
        SimpleOrm orm = new SimpleOrm();

        System.out.println("  第一步：保存三条用户数据（注意 id 由 ORM 生成并回填到实体）");
        User zhangsan = new User("demo_zhangsan", "张三", "zhangsan@example.com", "杭州", 1);
        User lisi = new User("demo_lisi", "李四", "lisi@example.com", "上海", 1);
        User wangwu = new User("demo_wangwu", "王五", "wangwu@example.com", "北京", 0);
        orm.save(zhangsan);
        orm.save(lisi);
        orm.save(wangwu);
        System.out.println("  保存后实体里的 id：" + zhangsan.getId() + " / " + lisi.getId() + " / " + wangwu.getId());
        System.out.println();

        System.out.println("  第二步：按 id 查询，观察 SELECT 语句与对象重建");
        orm.findById(User.class, zhangsan.getId()).ifPresentOrElse(
                user -> System.out.println("  查到：" + user),
                () -> System.out.println("  没查到"));
        orm.findById(User.class, 999999L);
        System.out.println();

        System.out.println("  第三步：更新城市与状态，观察 UPDATE 语句");
        zhangsan.setCity("宁波");
        zhangsan.setNickname("张三（已改）");
        boolean updated = orm.update(zhangsan);
        System.out.println("  更新结果：" + updated);
        orm.findById(User.class, zhangsan.getId()).ifPresent(user -> System.out.println("  更新后再查：" + user));
        System.out.println();

        System.out.println("  第四步：更新一个不存在的主键");
        User ghost = new User("ghost", "幽灵", null, "未知", 1);
        ghost.setId(999999L);
        System.out.println("  更新结果：" + orm.update(ghost));
        System.out.println();

        System.out.println("  第五步：查看「假数据库」里最终存了什么");
        orm.dump(User.class);
        System.out.println();

        System.out.println("  原理总结（这套机制就是 MyBatis 的核心）：");
        System.out.println("  1) 注解（@Table/@Column/@Id）把「对象模型」和「关系模型」的映射关系声明出来，");
        System.out.println("     相当于 Prisma 的 schema.prisma、TypeORM 的 @Entity/@Column。");
        System.out.println("  2) 反射（Field.setAccessible + Field.get/set）让框架不需要 setter 也能读写对象，");
        System.out.println("     这也是 MyBatis 要求实体有无参构造器、JPA 要求实体是可变 POJO 的原因。");
        System.out.println("  3) 拼 SQL：拿表名 + 列名 + 值按固定模板拼出 INSERT/SELECT/UPDATE/DELETE。");
        System.out.println("     真实框架把这一步拆成 SqlSource + MappedStatement，再交给 Executor 执行。");
        System.out.println("  4) 参数绑定：真实框架不会像本示例这样把值拼进 SQL（有注入风险），");
        System.out.println("     而是生成带 ? 的 PreparedStatement 再 setXxx，这一点在 SqlInjectionDemo 里演示。");
        System.out.println("  5) 结果映射：ResultSet 的列 -> 实体字段，就是本类的 mapRow 方法；");
        System.out.println("     MyBatis 的 resultMap / 自动驼峰映射都是这层逻辑的增强版。");
        System.out.println("  6) 会话与缓存：MyBatis 的 SqlSession 对应「一次数据库会话 + 一级缓存」，");
        System.out.println("     再加上 Mapper 接口的动态代理（你只写接口，框架生成实现），就是完整的 MyBatis。");
        System.out.println();
        System.out.println("  对照 MyBatis 的写法感受一下：");
        System.out.println("    @Mapper interface UserMapper { @Select(\"SELECT * FROM user WHERE id = #{id}\") User findById(Long id); }");
        System.out.println("    你只写了接口和 SQL，注解解析、SQL 拼装、参数绑定、结果映射、连接管理，全是框架帮你在做。");
    }
}

/*
 * ==================== 结论：这就是 MyBatis 的核心原理 ====================
 *
 * 把本示例的四步与 MyBatis 的组件一一对上：
 *
 * 1) 映射元数据
 *    本示例：@Table / @Column / @Id 注解；
 *    MyBatis：XML <resultMap>、注解 @Results、或「驼峰自动映射」；
 *    MyBatis-Plus：@TableName / @TableField / @TableId（几乎是同一套思路）。
 *
 * 2) 动态代理：你只写接口，框架生成实现
 *    本示例：直接调用 SimpleOrm 的方法（没有代理，属于简化）；
 *    MyBatis：MapperProxy 把接口方法调用翻译成「找到 MappedStatement -> 执行」。
 *
 * 3) SQL 生成与参数绑定
 *    本示例：字符串拼接（为了看清 SQL，故意不安全）；
 *    MyBatis：#{} 会生成 ? 并 setXxx，${} 才是拼接；这一步是防注入的关键。
 *
 * 4) 结果映射
 *    本示例：toEntity(...) / mapRow(ResultSet, ...) 用反射 set 字段；
 *    MyBatis：DefaultResultSetHandler 用反射 + TypeHandler 把列值转成字段类型。
 *
 * 5) 会话与事务（本阶段 JDBC 部分补上）
 *    本示例：无（内存 Map）；
 *    MyBatis：SqlSession 持有 Connection、事务边界与一级缓存；
 *    到了阶段 8，Spring 的 @Transactional 会接管 Connection 的提交与回滚。
 *
 * 所以「MyBatis 不过是一个 JDBC 的模板方法 + 反射映射器」，
 * 理解了这四步，再去看 MyBatis 的 XML 配置和插件机制就不会觉得神秘了。
 */
