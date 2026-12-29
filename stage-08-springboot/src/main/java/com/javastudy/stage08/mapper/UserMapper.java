package com.javastudy.stage08.mapper;

import com.javastudy.stage08.entity.User;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户持久层：用注解写 SQL，不写 XML。
 *
 * 【本节目标】
 * 1. 掌握 MyBatis 的 5 个注解：@Select / @Insert / @Update / @Delete / @Options。
 * 2. 理解 Mapper 接口为什么不需要实现类（JDK 动态代理 + SqlSession）。
 * 3. 学会用 @Param 给参数起名，以及为什么一定要写它。
 *
 * 【阅读顺序】
 * selectPage -> countByKeyword -> countByName -> findById -> insert -> update -> deleteById。
 *
 * 【观察点】
 * - ★ 接口没有实现类，为什么能调用？
 *   MapperScan 扫描到接口后，用 MapperFactoryBean 生成 JDK 动态代理对象注册进 Spring 容器。
 *   调用 findById 时，代理把它转成 "namespace + 方法名" 的 SQL 语句 id（如
 *   com.javastudy.stage08.mapper.UserMapper.findById），交给 SqlSession 执行。
 *   所以「接口全限定名 + 方法名」就是这条 SQL 的唯一坐标，改了包名/方法名都会导致找不到语句。
 * - ★ @Param 的作用：给参数起名，让 SQL 里能用 #{名字} 引用。
 *   只有一个参数时理论上可以省略（MyBatis 会按任意名字引用），但依赖编译参数 -parameters，
 *   多个参数时则必须写，否则只能写 #{arg0}/#{param1} 这种不可读的名字。
 *   本项目统一写 @Param，零歧义。
 * - #{} 与 ${} 的区别（安全关键）：
 *   #{} 会编译成 JDBC 的 PreparedStatement 占位符 ?，由驱动做参数转义，能防 SQL 注入；
 *   ${} 是字符串直接拼接，只能用于表名、排序字段这类"结构性"参数，并且必须由服务端白名单校验。
 *   本类全部用 #{}。
 * - 注解里能用动态 SQL 吗？能，用 &lt;script&gt; 把 XML 片段包起来（下面的 selectPage 就是）。
 *   SQL 一长（超过 20 行、多层 if）就该搬到 XML 或干脆换 MyBatis-Plus / JPA，可读性更好。
 * - H2 开着 MODE=MySQL 兼容模式，所以 LIMIT/OFFSET、CONCAT、AUTO_INCREMENT 都能用；
 *   但 MySQL 专有语法（ON DUPLICATE KEY UPDATE、INSERT IGNORE）在 H2 里会报错，别用。
 */
@Mapper
/*
 * ↑ 把本接口标记为 MyBatis 的映射器。
 * 启动类上已经写了 @MapperScan("com.javastudy.stage08.mapper")，两者任选其一即可；
 * 这里保留 @Mapper 是为了"接口本身自解释"，同时 IDE 能识别并给 SQL 做语法提示。
 */
public interface UserMapper {

    /**
     * 按关键字分页查询。
     * <p>
     * 这里用 &lt;script&gt; 包住 XML 片段，才能用 &lt;if&gt;、&lt;where&gt; 这些动态标签：
     * keyword 为空时不拼 LIKE 条件，&lt;where&gt; 会自动处理多余的 AND。
     * <p>
     * 几个易错点：
     * 1. 必须显式列出字段名，不要写 SELECT *：表结构变更时结果不可控，且不利于索引覆盖。
     * 2. 排序必须有确定顺序（ORDER BY id），否则翻页时同一条记录可能重复出现或被跳过。
     * 3. LIMIT #{limit} OFFSET #{offset} 是 MySQL/H2 语法；Oracle 要用 ROWNUM，SQL Server 用 OFFSET FETCH。
     *
     * @param keyword 模糊匹配的用户名片段，可为 null
     * @param offset  跳过多少条，由 page/size 换算而来
     * @param limit   本页取多少条
     */
    // 注意：动态 SQL 用「字符串数组」写法，数组元素会被空格拼接，拼出来的第一个字符就是 <script>。
    // 如果改用文本块（"""），内容会以换行符开头，MyBatis 判断「是否以 <script> 开头」可能不成立，
    // 结果把 <script> 当成普通 SQL 发给数据库而报语法错误——这是文本块 + 注解 SQL 的真实坑。
    @Select({"<script>",
            "SELECT id, name, email, age, status, created_at",
            "  FROM users",
            "<where>",
            "  <if test=\"keyword != null and keyword != ''\">",
            "    name LIKE CONCAT('%', #{keyword}, '%')",
            "  </if>",
            "</where>",
            " ORDER BY id",
            " LIMIT #{limit} OFFSET #{offset}",
            "</script>"})
    List<User> selectPage(@Param("keyword") String keyword,
                          @Param("offset") int offset,
                          @Param("limit") int limit);

    /**
     * 统计满足关键字的记录总数，供分页返回 total。
     * <p>
     * 条件必须与 selectPage 完全一致，否则会出现"总条数 8 条，但翻到第 2 页却空了"的诡异现象。
     * 真实项目里通常把这段条件抽成一个 &lt;sql id="keywordCondition"&gt; 片段复用。
     */
    @Select({"<script>",
            "SELECT COUNT(*)",
            "  FROM users",
            "<where>",
            "  <if test=\"keyword != null and keyword != ''\">",
            "    name LIKE CONCAT('%', #{keyword}, '%')",
            "  </if>",
            "</where>",
            "</script>"})
    long countByKeyword(@Param("keyword") String keyword);

    /**
     * 按用户名统计，用于唯一性校验。
     * <p>
     * excludeId 是给"修改"用的：改自己的资料时，不能把自己算成重名。
     * 注意 &lt;if&gt; 里不能用 "&lt;" 直接比较，XML 会把 &lt; 当标签起始符；
     * 这里改用 SQL 的 !=（H2 与 MySQL 都支持）绕开转义问题。
     *
     * @param name      用户名
     * @param excludeId 要排除的用户 id，新增时传 null
     */
    @Select({"<script>",
            "SELECT COUNT(*)",
            "  FROM users",
            " WHERE name = #{name}",
            "<if test=\"excludeId != null\">",
            "   AND id != #{excludeId}",
            "</if>",
            "</script>"})
    long countByName(@Param("name") String name, @Param("excludeId") Long excludeId);

    /**
     * 按主键查询。
     * <p>
     * 返回单条记录：查不到时 MyBatis 返回 null（不会抛异常），是否算错误由 service 决定。
     * 如果把返回值写成 Optional&lt;User&gt;，MyBatis 3.5+ 会自动包装，这里保持简单用 User。
     */
    @Select("SELECT id, name, email, age, status, created_at FROM users WHERE id = #{id}")
    User findById(@Param("id") Long id);

    /**
     * 新增。
     * <p>
     * @Options(useGeneratedKeys = true, keyProperty = "id") 等价于 JDBC 的
     * Statement.RETURN_GENERATED_KEYS：插入后把自增主键回填到入参对象的 id 字段上。
     * 没有它，插入完拿不到 id，只能再查一次（或者用 selectKey 先查序列）。
     * <p>
     * 注意 SQL 里没有 created_at：交给数据库默认值 CURRENT_TIMESTAMP，
     * 这样"谁创建的时间"由数据库统一决定，不依赖应用服务器时钟。
     *
     * @return 影响行数，正常为 1
     */
    @Insert("INSERT INTO users (name, email, age, status) VALUES (#{name}, #{email}, #{age}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(User user);

    /**
     * 全量更新（对应 PUT 语义），返回影响行数。
     * <p>
     * 返回 0 有两种可能：id 不存在，或者字段值与原值完全相同（MySQL 默认不把"值未变"算作更新行，
     * H2 同理）。所以用影响行数判断"是否更新成功"并不可靠，
     * service 里的做法是：先 findById 判存在，再执行 update。
     */
    @Update("UPDATE users SET name = #{name}, email = #{email}, age = #{age}, status = #{status} WHERE id = #{id}")
    int update(User user);

    /**
     * 按主键删除，返回影响行数（0 表示这条记录本来就不存在）。
     * <p>
     * 真实项目一般是"逻辑删除"：加一列 deleted，用 UPDATE ... SET deleted = 1 代替 DELETE，
     * 好处是数据可追溯、可恢复；代价是所有查询都要带 deleted = 0 条件（MyBatis-Plus 的 @TableLogic 可自动化）。
     */
    @Delete("DELETE FROM users WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
