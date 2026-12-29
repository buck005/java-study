package com.javastudy.stage06.miniorm;

import com.javastudy.stage06.miniorm.annotation.Column;
import com.javastudy.stage06.miniorm.annotation.Id;
import com.javastudy.stage06.miniorm.annotation.Table;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 【本节目标】
 * 用「注解 + 反射」手写一个迷你 ORM，彻底搞懂 MyBatis / MyBatis-Plus 在背后做了什么。
 * 本类不连接任何数据库：内部用 Map 当「假数据库」，只把生成的 SQL 打印出来。
 *
 * 【阅读顺序】
 * save（实体 -> insert 语句）-> findById（id -> select 语句 -> 实体）-> update（实体 -> update 语句）
 * -> mapRow（ResultSet -> 实体，真实数据库路径）-> 最后的 dump（查看假库内容）
 *
 * 【观察点】
 * - 生成 SQL 的所有信息都来自注解 + 反射：表名、列名、字段值，一个都不能少。
 * - 真正执行时参数应该用 ? 占位（PreparedStatement），本类为了看清楚 SQL 才把值拼进去。
 * - 手写的这 200 行就是 MyBatis 的核心原理；MyBatis 额外做的是「XML/注解解析、结果映射、缓存、插件」。
 *
 * 与前端 ORM 的对照：
 * - Prisma 靠 schema.prisma 生成类型安全的 client，TypeORM 靠装饰器 @Entity/@Column，
 *   本类对应的是 TypeORM 那条路线（装饰器/注解 + 反射）；Java 的「装饰器」就是注解。
 */
public class SimpleOrm {

    /** 假数据库：表名 -> (主键 -> 行数据)。真实数据库里这一层就是 InnoDB 的聚簇索引 */
    private final Map<String, Map<Long, Map<String, Object>>> fakeDatabase = new LinkedHashMap<>();

    /** 模拟数据库的自增主键，真实环境由 AUTO_INCREMENT 生成后通过 getGeneratedKeys 返回 */
    private final AtomicLong idGenerator = new AtomicLong(1000);

    /**
     * 保存实体：反射读注解拼 insert 语句，并把数据写进假数据库。
     *
     * 为什么 insert 里不出现 id 列：主键由数据库自增生成，程序不应该猜。
     * 真实流程是 executeUpdate 之后用 Statement.RETURN_GENERATED_KEYS 把 id 取回来，
     * 再 set 回实体（MyBatis 的 useGeneratedKeys="true" keyProperty="id" 就是干这个）。
     */
    public <T> T save(T entity) {
        Class<?> type = entity.getClass();
        String table = tableName(type);
        Field idField = idField(type);

        StringBuilder columnPart = new StringBuilder();
        StringBuilder valuePart = new StringBuilder();
        for (Map.Entry<Field, String> entry : columns(type).entrySet()) {
            if (entry.getKey().equals(idField)) {
                continue; // 自增主键不参与 insert
            }
            if (columnPart.length() > 0) {
                columnPart.append(", ");
                valuePart.append(", ");
            }
            columnPart.append(entry.getValue());
            valuePart.append(literal(read(entry.getKey(), entity)));
        }

        String sql = "INSERT INTO `" + table + "` (" + columnPart + ") VALUES (" + valuePart + ")";
        System.out.println("[SimpleORM] 生成 SQL: " + sql);

        long id = idGenerator.incrementAndGet();
        write(idField, entity, id);

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        for (Map.Entry<Field, String> entry : columns(type).entrySet()) {
            if (entry.getKey().equals(idField)) {
                continue;
            }
            row.put(entry.getValue(), read(entry.getKey(), entity));
        }
        fakeDatabase.computeIfAbsent(table, key -> new LinkedHashMap<>()).put(id, row);
        System.out.println("[SimpleORM] 已写入内存表 " + table + "，当前行数 " + fakeDatabase.get(table).size());
        return entity;
    }

    /**
     * 按主键查询：拼 select 语句，从假数据库取一行，再反射塞回一个新对象。
     * 返回 Optional 而不是 null，是阶段 5 讲过的约定：让调用方必须处理「查不到」。
     */
    public <T> Optional<T> findById(Class<T> type, long id) {
        String table = tableName(type);
        List<String> selectColumns = new ArrayList<>(columns(type).values());
        String sql = "SELECT " + String.join(", ", selectColumns) + " FROM `" + table + "` WHERE id = " + id;
        System.out.println("[SimpleORM] 生成 SQL: " + sql);

        Map<Long, Map<String, Object>> tableData = fakeDatabase.get(table);
        Map<String, Object> row = (tableData == null) ? null : tableData.get(id);
        if (row == null) {
            System.out.println("[SimpleORM] 未命中，返回 Optional.empty()");
            return Optional.empty();
        }
        return Optional.of(toEntity(type, row));
    }

    /**
     * 更新实体：按 @Id 生成 where 条件，其余字段全部进 set 子句。
     *
     * 坑：真实项目里「全字段更新」会把没改过的字段也覆盖一遍（包括别人刚改的），
     * 所以 MyBatis 有 updateSelective，MyBatis-Plus 有 updateById 的 null 跳过策略。
     */
    public <T> boolean update(T entity) {
        Class<?> type = entity.getClass();
        String table = tableName(type);
        Field idField = idField(type);
        Object idValue = read(idField, entity);
        if (!(idValue instanceof Number number)) {
            throw new IllegalStateException("@Id 字段必须是数字类型，当前：" + idField.getType());
        }
        long id = number.longValue();

        StringBuilder setPart = new StringBuilder();
        for (Map.Entry<Field, String> entry : columns(type).entrySet()) {
            if (entry.getKey().equals(idField)) {
                continue;
            }
            if (setPart.length() > 0) {
                setPart.append(", ");
            }
            setPart.append(entry.getValue()).append(" = ").append(literal(read(entry.getKey(), entity)));
        }

        String sql = "UPDATE `" + table + "` SET " + setPart + " WHERE id = " + id;
        System.out.println("[SimpleORM] 生成 SQL: " + sql);

        Map<Long, Map<String, Object>> tableData = fakeDatabase.get(table);
        if (tableData == null || !tableData.containsKey(id)) {
            System.out.println("[SimpleORM] 更新失败：id=" + id + " 不存在（对应真实环境 affected rows = 0）");
            return false;
        }

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        for (Map.Entry<Field, String> entry : columns(type).entrySet()) {
            if (entry.getKey().equals(idField)) {
                continue;
            }
            row.put(entry.getValue(), read(entry.getKey(), entity));
        }
        tableData.put(id, row);
        System.out.println("[SimpleORM] 更新成功，对应真实环境 affected rows = 1");
        return true;
    }

    /**
     * ResultSet -> 实体：真实数据库路径上的映射逻辑。
     * 本示例的 Demo 用内存 Map 走不到这里，但方法是完整的，接上 MySQL 后直接可用。
     *
     * 为什么用 getObject(列名)：JDBC 会按列的类型转换成对应的 Java 类型，
     * 字符串/数字/时间都能拿到合适对象，比 getString 硬转更安全。
     */
    public <T> T mapRow(ResultSet rs, Class<T> type) throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        for (String column : columns(type).values()) {
            row.put(column, rs.getObject(column));
        }
        return toEntity(type, row);
    }

    /** 打印假数据库里某张表的全部行，用于观察「ORM 到底存了什么」 */
    public void dump(Class<?> type) {
        String table = tableName(type);
        Map<Long, Map<String, Object>> tableData = fakeDatabase.get(table);
        if (tableData == null) {
            System.out.println("[SimpleORM] 内存表 " + table + " 还没有任何数据");
            return;
        }
        System.out.println("[SimpleORM] 内存表 " + table + " 共 " + tableData.size() + " 行：");
        for (Map.Entry<Long, Map<String, Object>> entry : tableData.entrySet()) {
            System.out.println("    id=" + entry.getKey() + " -> " + entry.getValue());
        }
    }

    // ==================== 反射工具方法 ====================

    /** 读 @Table 拿表名；没有注解就用类名的下划线形式（UserProfile -> user_profile） */
    public static String tableName(Class<?> type) {
        Table table = type.getAnnotation(Table.class);
        if (table != null && !table.name().isBlank()) {
            return table.name();
        }
        return camelToSnake(type.getSimpleName());
    }

    /** 收集「字段 -> 列名」，保持声明顺序（insert 语句的列顺序因此稳定、好读） */
    private static Map<Field, String> columns(Class<?> type) {
        Map<Field, String> result = new LinkedHashMap<>();
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) {
                continue;
            }
            field.setAccessible(true);
            Column column = field.getAnnotation(Column.class);
            String name = (column != null && !column.name().isBlank()) ? column.name() : camelToSnake(field.getName());
            result.put(field, name);
        }
        return result;
    }

    /** 找 @Id 字段；找不到或找到多个都直接抛异常，把错误暴露在启动阶段 */
    private static Field idField(Class<?> type) {
        Field found = null;
        for (Field field : type.getDeclaredFields()) {
            if (field.isAnnotationPresent(Id.class)) {
                if (found != null) {
                    throw new IllegalStateException(type.getName() + " 上出现了多个 @Id，ORM 无法确定主键");
                }
                field.setAccessible(true);
                found = field;
            }
        }
        if (found == null) {
            throw new IllegalStateException(type.getName() + " 缺少 @Id 注解");
        }
        return found;
    }

    /** Map 行数据 -> 实体对象：要求有无参构造器（和 MyBatis 的要求一样） */
    private static <T> T toEntity(Class<T> type, Map<String, Object> row) {
        try {
            var constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            T entity = constructor.newInstance();
            for (Map.Entry<Field, String> entry : columns(type).entrySet()) {
                Object value = row.get(entry.getValue());
                if (value != null) {
                    write(entry.getKey(), entity, convert(value, entry.getKey().getType()));
                }
            }
            return entity;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("反射创建实体失败：" + type.getName() + "，请确认存在无参构造器", e);
        }
    }

    private static Object read(Field field, Object target) {
        try {
            return field.get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("读取字段失败：" + field.getName(), e);
        }
    }

    private static void write(Field field, Object target, Object value) {
        try {
            field.set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("写入字段失败：" + field.getName(), e);
        }
    }

    /** 简单类型转换：真实 ORM 用的是 TypeHandler 机制，这里只覆盖最常用的几种 */
    private static Object convert(Object value, Class<?> targetType) {
        if (targetType.isInstance(value)) {
            return value;
        }
        if (value instanceof Number number) {
            if (targetType == Long.class || targetType == long.class) {
                return number.longValue();
            }
            if (targetType == Integer.class || targetType == int.class) {
                return number.intValue();
            }
            if (targetType == Double.class || targetType == double.class) {
                return number.doubleValue();
            }
            if (targetType == BigDecimal.class) {
                return new BigDecimal(number.toString());
            }
        }
        return value;
    }

    /** 把 Java 值变成 SQL 字面量；真实框架这里是 setObject，交给 PreparedStatement 处理 */
    private static String literal(Object value) {
        if (value == null) {
            return "NULL";
        }
        if (value instanceof Number) {
            return value.toString();
        }
        if (value instanceof Boolean bool) {
            return bool ? "1" : "0";
        }
        return "'" + value.toString().replace("'", "''") + "'";
    }

    private static String camelToSnake(String name) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) {
                    sb.append('_');
                }
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
