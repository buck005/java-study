-- =============================================================
-- 阶段 6：20 条查询练习 + 5 个 EXPLAIN 分析（MySQL 8.0+）
-- 前置：先执行 schema.sql 与 data.sql
-- 执行：mysql -u root -p javastudy < queries.sql
--
-- 使用方法：
--   1) 先看题目，自己写一遍，不要直接往下看答案；
--   2) 再对照「参考答案」与「一句话解释」；
--   3) 每题都能说出「为什么这么写 / 能不能走索引」，比背语法重要。
--
-- 难度顺序：单表条件 -> 排序分页 -> 聚合分组 -> 多表 JOIN -> 子查询 -> 窗口函数 -> 索引分析
-- =============================================================

USE javastudy;

-- -------------------------------------------------------------
-- 题目 1（单表条件）：查出所有「上架且未删除」的商品 id、名称、价格
-- 考点：逻辑删除字段必须带在条件里；status 与 deleted 是两回事
-- -------------------------------------------------------------
SELECT id, name, price
FROM product
WHERE status = 1
  AND deleted = 0;
-- 解释：deleted = 0 是逻辑删除的约定，漏掉就会把已删数据查出来；status 是业务状态（上下架）。

-- -------------------------------------------------------------
-- 题目 2（排序 + 分页）：商品按价格从高到低，取第 2 页，每页 3 条
-- 考点：ORDER BY 必须稳定（价格相同要有第二排序键）；深分页问题
-- -------------------------------------------------------------
SELECT id, name, price
FROM product
WHERE deleted = 0
ORDER BY price DESC, id ASC
LIMIT 3 OFFSET 3;
-- 解释：LIMIT 3 OFFSET 3 等价于 LIMIT 3,3；价格重复时用 id 兜底排序，否则分页会出现重复/漏行。
-- 深分页（OFFSET 很大）会扫描并丢弃前面所有行，优化方式见文件末尾 EXPLAIN 部分的说明。

-- -------------------------------------------------------------
-- 题目 3（模糊查询）：查名称包含「手机」的商品
-- 考点：前置通配符 %xxx 无法使用 B+ 树索引；对照上面前端常写的 includes()
-- -------------------------------------------------------------
SELECT id, name
FROM product
WHERE name LIKE '%手机%';
-- 解释：% 在最左边时索引失效（只能全表扫描）；若一定要前缀模糊搜索，应使用全文索引或搜索引擎。

-- -------------------------------------------------------------
-- 题目 4（范围与集合）：价格在 1000~5000 之间、且属于分类 3 或 4 的商品
-- 考点：BETWEEN 是闭区间；IN 与 OR 的等价关系
-- -------------------------------------------------------------
SELECT id, name, price, category_id
FROM product
WHERE price BETWEEN 1000 AND 5000
  AND category_id IN (3, 4);
-- 解释：BETWEEN 含两端；IN 列表一般会被优化成范围扫描，但列表很长时可读性差，考虑临时表或 JOIN。

-- -------------------------------------------------------------
-- 题目 5（NULL 处理）：查出所有「尚未支付」的订单
-- 考点：NULL 不能用 = 比较，必须用 IS NULL；NULL 参与比较结果是 UNKNOWN
-- -------------------------------------------------------------
SELECT id, order_no, status, pay_time
FROM orders
WHERE pay_time IS NULL
  AND status = 0;
-- 解释：pay_time = NULL 永远不成立，这是 SQL 新手最常见的错误之一；用 status 再确认一次语义更稳。

-- -------------------------------------------------------------
-- 题目 6（聚合）：统计有效订单（排除已取消）的总单数与总金额
-- 考点：COUNT(*) / COUNT(列) / SUM 的区别；聚合函数会忽略 NULL
-- -------------------------------------------------------------
SELECT COUNT(*)            AS order_count,
       SUM(total_amount)   AS total_amount,
       ROUND(AVG(total_amount), 2) AS avg_amount
FROM orders
WHERE status <> 4
  AND deleted = 0;
-- 解释：COUNT(*) 数行数，COUNT(列) 不数 NULL；SUM/AVG 自动忽略 NULL，所以 avg 的分母是「非空行数」。

-- -------------------------------------------------------------
-- 题目 7（分组 + HAVING）：按用户统计订单数，只保留下单次数 >= 2 的用户
-- 考点：WHERE 过滤行，HAVING 过滤分组；HAVING 里可以用聚合函数
-- -------------------------------------------------------------
SELECT user_id, COUNT(*) AS order_count, SUM(total_amount) AS total_amount
FROM orders
WHERE status <> 4
GROUP BY user_id
HAVING COUNT(*) >= 2
ORDER BY order_count DESC;
-- 解释：WHERE 在分组前执行（不能写聚合），HAVING 在分组后执行（可以写聚合）。

-- -------------------------------------------------------------
-- 题目 8（分组统计）：按订单状态统计单数与金额，并把状态翻译成中文
-- 考点：CASE WHEN 做字段翻译；GROUP BY 的列要在 SELECT 里出现
-- -------------------------------------------------------------
SELECT status,
       CASE status
           WHEN 0 THEN '待支付'
           WHEN 1 THEN '已支付'
           WHEN 2 THEN '已发货'
           WHEN 3 THEN '已完成'
           WHEN 4 THEN '已取消'
           ELSE '未知'
       END        AS status_name,
       COUNT(*)   AS order_count,
       SUM(total_amount) AS total_amount
FROM orders
GROUP BY status
ORDER BY status;
-- 解释：状态字典建议放在代码枚举或字典表里；用 CASE 只是为了练习。

-- -------------------------------------------------------------
-- 题目 9（三表 INNER JOIN）：订单明细清单，带用户名与商品名
-- 考点：JOIN 的执行顺序由优化器决定，你只负责写清关联条件
-- -------------------------------------------------------------
SELECT o.order_no,
       u.username,
       u.city,
       i.product_name,
       i.price,
       i.quantity,
       i.amount
FROM orders o
         INNER JOIN `user` u ON u.id = o.user_id
         INNER JOIN order_item i ON i.order_id = o.id
WHERE o.status <> 4
ORDER BY o.created_at DESC, i.id ASC;
-- 解释：INNER JOIN 只保留三张表都能匹配上的行；关联列都必须有索引，否则会退化成嵌套循环全表扫描。

-- -------------------------------------------------------------
-- 题目 10（LEFT JOIN）：每个用户的订单数，包含一单都没下的用户
-- 考点：LEFT JOIN 保留左表全部行；COUNT(右表列) 才能正确得到 0
-- -------------------------------------------------------------
SELECT u.id,
       u.username,
       COUNT(o.id)  AS order_count,
       COALESCE(SUM(o.total_amount), 0) AS total_amount
FROM `user` u
         LEFT JOIN orders o ON o.user_id = u.id AND o.deleted = 0
WHERE u.deleted = 0
GROUP BY u.id, u.username
ORDER BY order_count DESC, u.id;
-- 解释：这里用 COUNT(o.id) 而不是 COUNT(*)：没有任何订单时 o.id 是 NULL，COUNT 得到 0；
-- 写成 COUNT(*) 会得到 1（因为 LEFT JOIN 补出来的那一行本身也算一行），这是经典坑。
-- 另外把「右表的过滤条件」写在 ON 里，而不是 WHERE 里，否则 LEFT JOIN 会退化成 INNER JOIN。

-- -------------------------------------------------------------
-- 题目 11（按城市统计）：每个城市的下单用户数（同一用户多单只算一次）
-- 考点：COUNT(DISTINCT ...) 去重计数
-- -------------------------------------------------------------
SELECT u.city,
       COUNT(DISTINCT o.user_id) AS buyer_count
FROM `user` u
         INNER JOIN orders o ON o.user_id = u.id
WHERE o.deleted = 0
GROUP BY u.city
ORDER BY buyer_count DESC;
-- 解释：不加 DISTINCT 统计的是订单数而不是用户数；用户数、订单数、销售额是三个不同口径，别混。
-- 注意：city 为 NULL 的用户会被分到一组（NULL 在 GROUP BY 里算同一组）。

-- -------------------------------------------------------------
-- 题目 12（WHERE IN 子查询）：买过「手机数码」这一大类下任一商品的用户
-- 考点：子查询先算出 id 集合，再在外层过滤；IN 与 EXISTS 的选择
-- -------------------------------------------------------------
SELECT DISTINCT u.id, u.username, u.city
FROM `user` u
         INNER JOIN orders o ON o.user_id = u.id
WHERE o.id IN (SELECT i.order_id
               FROM order_item i
                        INNER JOIN product p ON p.id = i.product_id
               WHERE p.category_id IN (1, 3));
-- 解释：返回的是一批 id，适合用 IN；子查询结果集很大时，MySQL 8 会把它改写成半连接（semi-join），比手写 EXISTS 更聪明。

-- -------------------------------------------------------------
-- 题目 13（标量/派生表子查询）：价格高于全站平均价的商品
-- 考点：子查询返回单值可以当常量用；派生表必须起别名
-- -------------------------------------------------------------
SELECT p.name,
       p.price,
       (SELECT ROUND(AVG(price), 2) FROM product WHERE deleted = 0) AS avg_price
FROM product p
WHERE p.deleted = 0
  AND p.price > (SELECT AVG(price) FROM product WHERE deleted = 0)
ORDER BY p.price DESC;
-- 解释：标量子查询返回一行一列，可以在 SELECT / WHERE 里当常量；它在逻辑上只算一次，但不同版本优化程度不同。

-- -------------------------------------------------------------
-- 题目 14（EXISTS）：有过「待支付」订单的用户
-- 考点：EXISTS 只关心有没有，不关心有几行，找到即停
-- -------------------------------------------------------------
SELECT u.id, u.username
FROM `user` u
WHERE EXISTS (SELECT 1
              FROM orders o
              WHERE o.user_id = u.id
                AND o.status = 0
                AND o.deleted = 0);
-- 解释：EXISTS 里写 SELECT 1 就够了（不关心列内容）；关联条件写在子查询里，语义是「相关子查询」。

-- -------------------------------------------------------------
-- 题目 15（相关子查询取最新一条）：每个用户最近一笔订单
-- 考点：NOT EXISTS 求「没有更晚的」；这是窗口函数出现之前的经典写法
-- -------------------------------------------------------------
SELECT u.username, o.order_no, o.total_amount, o.created_at
FROM orders o
         INNER JOIN `user` u ON u.id = o.user_id
WHERE o.deleted = 0
  AND NOT EXISTS (SELECT 1
                  FROM orders o2
                  WHERE o2.user_id = o.user_id
                    AND o2.deleted = 0
                    AND (o2.created_at > o.created_at
                      OR (o2.created_at = o.created_at AND o2.id > o.id)));
-- 解释：比较「有没有更晚的同用户订单」，没有就是最新一笔；同一时刻要再用 id 比较，否则会返回多行。
-- 用窗口函数（题目 16）写同样需求更直观。

-- -------------------------------------------------------------
-- 题目 16（窗口函数）：每个品类按销量取 Top3 商品
-- 考点：ROW_NUMBER / RANK / DENSE_RANK 的区别；PARTITION BY + ORDER BY
-- -------------------------------------------------------------
SELECT category_id, product_id, product_name, sold_qty, rn
FROM (SELECT p.category_id,
             p.id   AS product_id,
             p.name AS product_name,
             SUM(i.quantity) AS sold_qty,
             ROW_NUMBER() OVER (PARTITION BY p.category_id ORDER BY SUM(i.quantity) DESC, p.id) AS rn
      FROM product p
               INNER JOIN order_item i ON i.product_id = p.id
               INNER JOIN orders o ON o.id = i.order_id AND o.status <> 4
      GROUP BY p.category_id, p.id, p.name) t
WHERE rn <= 3
ORDER BY category_id, rn;
-- 解释：窗口函数不会减少行数，所以必须用「派生表 + WHERE」再过滤名次；
-- ROW_NUMBER 序号连续不重复，RANK 并列会跳号，DENSE_RANK 并列不跳号，按业务口径选。

-- -------------------------------------------------------------
-- 题目 17（窗口函数累计）：每天的订单金额，以及按日期累计的金额
-- 考点：SUM(...) OVER (ORDER BY ...) 默认是「从第一行到当前行」的累计
-- -------------------------------------------------------------
SELECT DATE(created_at) AS order_date,
       COUNT(*)         AS order_count,
       SUM(total_amount) AS day_amount,
       SUM(SUM(total_amount)) OVER (ORDER BY DATE(created_at)) AS cumulative_amount
FROM orders
WHERE status <> 4
  AND deleted = 0
GROUP BY DATE(created_at)
ORDER BY order_date;
-- 解释：外层 SUM 是分组求和，里面的 OVER 是基于结果集再做累计窗口，所以写成 SUM(SUM(...)) OVER (...)。

-- -------------------------------------------------------------
-- 题目 18（近 7 天）：最近 7 天每天的订单金额
-- 考点：用「当前时间往前推」而不是写死日期；日期函数作用在列上会影响索引
-- -------------------------------------------------------------
SELECT DATE(created_at) AS order_date,
       COUNT(*)         AS order_count,
       SUM(total_amount) AS day_amount
FROM orders
WHERE deleted = 0
  AND status <> 4
  AND created_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
GROUP BY DATE(created_at)
ORDER BY order_date;
-- 解释：DATE_SUB(CURDATE(), INTERVAL 6 DAY) 表示含今天在内的 7 天；
-- 范围条件写在 created_at 上可以走 idx_created_at；如果写成 DATE(created_at) >= ...，列被函数包住就失效了。

-- -------------------------------------------------------------
-- 题目 19（未支付订单明细）：列出所有待支付订单及其明细，带用户联系方式
-- 考点：多表 JOIN + 状态过滤；LEFT JOIN 保证没有明细的订单也能出现
-- -------------------------------------------------------------
SELECT o.order_no,
       u.username,
       u.phone,
       o.total_amount,
       i.product_name,
       i.quantity,
       i.amount,
       o.created_at
FROM orders o
         INNER JOIN `user` u ON u.id = o.user_id
         LEFT JOIN order_item i ON i.order_id = o.id
WHERE o.status = 0
  AND o.deleted = 0
ORDER BY o.created_at DESC, i.id;
-- 解释：待支付订单是「超时取消」定时任务的输入；用 LEFT JOIN 是为了兼容「订单没有任何明细」的脏数据场景。

-- -------------------------------------------------------------
-- 题目 20（库存预警）：库存低于预警阈值的商品
-- 考点：JOIN 两张表 + 列间比较（不是与常量比较）；这种比较无法走索引
-- -------------------------------------------------------------
SELECT p.id, p.name, s.quantity, s.warn_threshold
FROM stock s
         INNER JOIN product p ON p.id = s.product_id
WHERE p.deleted = 0
  AND s.quantity < s.warn_threshold
ORDER BY s.quantity ASC;
-- 解释：quantity < warn_threshold 是「列和列比」，B+ 树索引帮不上忙，只能扫；
-- 数据量大时要考虑加一列 is_warning（写入时维护）或定期跑离线任务。

-- -------------------------------------------------------------
-- 附加题 21（对账）：找出「订单总额」与「明细合计」不一致的订单
-- 考点：聚合 + HAVING 做数据校验，这是线上排查钱的常用手段
-- -------------------------------------------------------------
SELECT o.id, o.order_no, o.total_amount, SUM(i.amount) AS item_total
FROM orders o
         INNER JOIN order_item i ON i.order_id = o.id
GROUP BY o.id, o.order_no, o.total_amount
HAVING o.total_amount <> SUM(i.amount);
-- 解释：这份数据是自洽的，所以结果为空；真实系统里这类 SQL 要定期跑（对账任务）。

-- =============================================================
-- 第二部分：5 个 EXPLAIN 分析练习
-- 用法：在 SQL 前加 EXPLAIN（MySQL 8 还支持 EXPLAIN ANALYZE 看真实耗时）
-- 重点看四列：type / key / rows / Extra
--   type：const > eq_ref > ref > range > index > ALL（越靠左越好，ALL 是全表扫描）
--   key：实际用到的索引，NULL 表示没走索引
--   rows：预估扫描行数，越小越好
--   Extra：Using index（覆盖索引，很好）、Using filesort / Using temporary（要多留意）
-- =============================================================

-- EXPLAIN 1（主键查询）：主键等值查询
EXPLAIN
SELECT id, username FROM `user` WHERE id = 1;
-- 期望：type=const，key=PRIMARY，rows=1。
-- 分析：主键是聚簇索引，等值命中直接定位到页内记录，这是最快的情况。

-- EXPLAIN 2（唯一索引）：按用户名登录
EXPLAIN
SELECT id, username, password_hash FROM `user` WHERE username = 'zhangsan';
-- 期望：type=const（唯一索引等值），key=uk_username。
-- 分析：登录接口就是这条 SQL，唯一索引既保证业务不重复又提供 O(1) 查找。

-- EXPLAIN 3（复合索引最左前缀）：按用户查他的订单，按时间倒序
EXPLAIN
SELECT id, order_no, total_amount, created_at
FROM orders
WHERE user_id = 1
ORDER BY created_at DESC
LIMIT 5;
-- 期望：type=ref，key=idx_user_created，Extra 里没有 Using filesort。
-- 分析：(user_id, created_at) 的列顺序刚好同时满足「过滤」与「排序」，所以排序不需要额外排序操作。

-- EXPLAIN 4（违反最左前缀）：只用复合索引的第二列
EXPLAIN
SELECT id, order_no FROM orders WHERE created_at >= '2026-12-25 00:00:00';
-- 期望：key 可能是 idx_created_at（因为单独建了 created_at 索引），
--       如果把 idx_created_at 删掉，这里就会变成 type=ALL 全表扫描。
-- 分析：复合索引 (user_id, created_at) 不能被「只用 created_at」的查询复用，
--       这就是「最左前缀原则」；所以给高频单列查询补一个单列索引是合理的。

-- EXPLAIN 5（索引失效三连）：函数、前置通配符、隐式类型转换
EXPLAIN
SELECT id FROM orders WHERE DATE(created_at) = '2026-12-25';
-- 期望：type=ALL，key=NULL。
-- 分析：列被函数包住，B+ 树无法按列值定位，只能逐行算 DATE()。
--       改写成范围条件就能走索引：created_at >= '2026-12-25 00:00:00' AND created_at < '2026-12-26 00:00:00'。

EXPLAIN
SELECT id FROM product WHERE name LIKE '%手机%';
-- 期望：type=ALL。
-- 分析：前置通配符无法利用最左前缀，索引失效；改成 '手机%' 才能走 idx_name。

EXPLAIN
SELECT id FROM `user` WHERE phone = 13800000001;
-- 期望：type=ALL（phone 没有索引），且可能触发隐式类型转换。
-- 分析：phone 是 VARCHAR，用数字比较会把列转成数字（列被函数处理）→ 即使建了索引也会失效。
--       前端传参一律按字符串处理，接口层做类型校验，不要依赖数据库隐式转换。

-- 最后一个思考题（不写答案）：
-- 订单列表页「第 1000 页」用 LIMIT 10000, 20 会越来越慢，为什么？给出两种优化思路。
-- 提示：延迟关联（先用覆盖索引取出主键再回表）、游标分页（WHERE id < 上一页最后一个 id）。
