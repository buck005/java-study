-- =============================================================
-- 阶段 6：电商场景建表脚本（MySQL 8.0+）
-- 执行方式（二选一）：
--   1) 命令行：mysql -u root -p < schema.sql
--   2) 客户端：在 Navicat / DataGrip / MySQL Workbench 里整段执行
--
-- 设计约定（看懂这几条，后面的索引和查询才讲得通）：
--   1) 金额一律 DECIMAL(12,2)，不用 FLOAT/DOUBLE：
--      二进制浮点存不下 0.1 这类十进制小数，和 JS 里 0.1 + 0.2 !== 0.3 是同一个根源；
--      后端金额对应 Java 的 BigDecimal，绝不用 double。
--   2) 每张表都有 created_at / updated_at：
--      created_at 用于「近 7 天」这类统计，updated_at 用于排查「这行数据什么时候被改过」。
--   3) 逻辑删除字段 deleted（0 未删除 / 1 已删除）：
--      订单、用户这类数据不能物理删除（要留痕、要能追溯），查询时统一带 deleted = 0。
--   4) 本脚本故意不建真实外键约束，只在注释里写清楚关联关系：
--      互联网业务常见做法是「外键由应用层保证」。原因有三个：
--        a. 外键会在写入时加额外的锁，高并发下锁竞争明显；
--        b. 分库分表之后外键根本没法跨库；
--        c. 数据迁移、批量导入时外键会让顺序变得非常麻烦。
--      但写 JOIN 时仍然把 user_id 当外键一样用，语义不变。
--   5) 主键统一 BIGINT UNSIGNED AUTO_INCREMENT（聚簇索引，插入有序，避免页分裂）；
--      业务唯一标识（订单号）用单独的唯一索引，不让它当主键。
-- =============================================================

CREATE DATABASE IF NOT EXISTS javastudy DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE javastudy;

-- 按依赖顺序删除（先子后父），方便反复重跑脚本
DROP TABLE IF EXISTS order_item;
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS stock;
DROP TABLE IF EXISTS product;
DROP TABLE IF EXISTS category;
DROP TABLE IF EXISTS account;
DROP TABLE IF EXISTS `user`;

-- -------------------------------------------------------------
-- 1) 用户表 user
-- 设计理由：
--   - username 是业务唯一键，登录靠它查，所以建唯一索引 uk_username；
--     唯一索引既保证不重复，也让「按用户名登录」这个最高频查询走索引。
--   - password_hash 存哈希（BCrypt 等），永不存明文；字段名带 hash 是为了提醒后来人。
--   - city 建普通索引：运营会按城市做用户分布统计（见 queries.sql 第 11 题）。
--   - deleted 参与查询条件，但它区分度太低（绝大多数是 0），单列索引没意义，
--     所以不单独建索引，而是放进复合索引里（见 orders 表）。
-- 注意：user 在 MySQL 里不是保留字，但为了不和 mysql 系统库的 user 表混淆，统一加反引号。
-- -------------------------------------------------------------
CREATE TABLE `user` (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    username      VARCHAR(50)     NOT NULL                COMMENT '登录名，业务唯一',
    password_hash VARCHAR(100)    NOT NULL                COMMENT '密码哈希，绝不存明文',
    nickname      VARCHAR(50)              DEFAULT NULL   COMMENT '昵称',
    email         VARCHAR(100)             DEFAULT NULL   COMMENT '邮箱',
    phone         VARCHAR(20)              DEFAULT NULL   COMMENT '手机号',
    city          VARCHAR(50)              DEFAULT NULL   COMMENT '所在城市，用于城市维度统计',
    status        TINYINT         NOT NULL DEFAULT 1      COMMENT '1 正常 / 0 禁用',
    deleted       TINYINT         NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 未删 / 1 已删',
    created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_city (city),
    KEY idx_created_at (created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='用户表';

-- -------------------------------------------------------------
-- 2) 账户表 account（余额 + 乐观锁）
-- 设计理由：
--   - 余额不放在 user 表：账户是「钱」，用户是「人」，生命周期与访问频率都不同，
--     拆开之后账户表可以单独做流水、单独加锁，也方便以后接支付系统。
--   - balance 用 DECIMAL(12,2)，金额计算在 Java 侧用 BigDecimal。
--   - version 是乐观锁版本号：扣款时 UPDATE ... WHERE id = ? AND version = ?，
--     影响行数为 0 说明被别人改过，需要重试（阶段 8 的 @Version 就是这个思路）。
--   - user_id 建唯一索引：一个用户一个账户，同时保证「按用户查账户」走索引。
-- 事务演示（TransactionDemo）就是用这张表做转账：扣款 + 入账必须在同一个事务里。
-- -------------------------------------------------------------
CREATE TABLE account (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT UNSIGNED NOT NULL                COMMENT '关联 user.id（逻辑外键，不建物理外键）',
    balance    DECIMAL(12, 2)  NOT NULL DEFAULT 0.00   COMMENT '可用余额',
    version    INT             NOT NULL DEFAULT 0      COMMENT '乐观锁版本号',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='资金账户表';

-- -------------------------------------------------------------
-- 3) 商品分类表 category
-- 设计理由：
--   - 用 parent_id 做自关联实现多级分类（parent_id = 0 表示一级分类），
--     比「一级分类/二级分类各一张表」灵活，新增层级不用改表。
--   - 自关联查询需要按 parent_id 找子节点，所以建 idx_parent_id。
--   - sort_no 只用于后台展示排序，不建索引（排序发生在结果集很小的时候）。
-- -------------------------------------------------------------
CREATE TABLE category (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    parent_id  BIGINT UNSIGNED NOT NULL DEFAULT 0      COMMENT '父分类 id，0 表示一级分类',
    name       VARCHAR(50)     NOT NULL                COMMENT '分类名',
    sort_no    INT             NOT NULL DEFAULT 0      COMMENT '后台展示排序号',
    deleted    TINYINT         NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_parent_id (parent_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='商品分类表';

-- -------------------------------------------------------------
-- 4) 商品表 product
-- 设计理由：
--   - price 用 DECIMAL(10,2)；不要用 INT 存「分」再除 100 吗？两种都行，
--     但用 DECIMAL 可读性更好，注意 Java 侧必须用 BigDecimal 接收。
--   - 库存不放在 product：库存是高频更新字段，而商品信息是低频更新、以读为主。
--     放一起会让「商品详情」和「扣库存」争同一行锁，热点集中；拆到 stock 表更合理。
--   - 建复合索引 (category_id, status)：列表页固定是「某分类下上架商品」，
--     复合索引符合最左前缀，能同时过滤分类与状态；单建 category_id 索引就不够了。
--   - 商品名搜索理论上要全文索引或搜索引擎，这里只演示普通索引 + 前缀匹配的失效场景。
-- -------------------------------------------------------------
CREATE TABLE product (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    category_id BIGINT UNSIGNED NOT NULL                COMMENT '关联 category.id',
    name        VARCHAR(100)    NOT NULL                COMMENT '商品名',
    price       DECIMAL(10, 2)  NOT NULL                COMMENT '单价，Java 侧用 BigDecimal',
    description TEXT                                    COMMENT '商品描述',
    status      TINYINT         NOT NULL DEFAULT 1      COMMENT '1 上架 / 0 下架',
    deleted     TINYINT         NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_category_status (category_id, status),
    KEY idx_name (name)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='商品表';

-- -------------------------------------------------------------
-- 5) 库存表 stock
-- 设计理由：
--   - 与 product 一对一，product_id 建唯一索引 uk_product_id：
--     既保证一个商品一条库存记录，也让「按商品查库存」走索引。
--   - quantity 是热点字段，扣减必须用 UPDATE stock SET quantity = quantity - ? WHERE product_id = ? AND quantity >= ?
--     这种「在数据库里算」的写法，绝不能先 SELECT 再写回（并发下会超卖）。
--   - warn_threshold 用于库存预警（见 queries.sql 第 20 题）。
-- -------------------------------------------------------------
CREATE TABLE stock (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    product_id     BIGINT UNSIGNED NOT NULL                COMMENT '关联 product.id',
    quantity       INT             NOT NULL DEFAULT 0      COMMENT '当前库存',
    warn_threshold INT             NOT NULL DEFAULT 10     COMMENT '预警阈值，低于它要补货',
    created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_id (product_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='库存表';

-- -------------------------------------------------------------
-- 6) 订单主表 orders
-- 设计理由：
--   - order_no 是给用户看的业务单号，必须唯一（uk_order_no），
--     同时它是「按单号查订单」的唯一入口，唯一索引顺带解决查询性能。
--   - total_amount 是下单时的金额快照，不随商品调价变化；这是电商的核心概念「快照」。
--   - status：0 待支付 / 1 已支付 / 2 已发货 / 3 已完成 / 4 已取消。
--     用 TINYINT 而不是 ENUM：ENUM 改值要 ALTER TABLE，业务状态几乎一定会变。
--   - 索引 idx_user_created (user_id, created_at)：
--     用户端「我的订单」固定按 user_id 过滤、按 created_at 倒序分页，
--     复合索引一次性满足过滤 + 排序，避免 filesort。
--   - 索引 idx_status_created (status, created_at)：
--     后台按状态捞单（如「所有待支付订单」）并按时间排序。
--   - idx_created_at 供「近 7 天每天成交额」这类按时间范围扫描的统计使用。
-- -------------------------------------------------------------
CREATE TABLE orders (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_no     VARCHAR(32)     NOT NULL                COMMENT '业务单号，全局唯一',
    user_id      BIGINT UNSIGNED NOT NULL                COMMENT '关联 user.id',
    total_amount DECIMAL(12, 2)  NOT NULL DEFAULT 0.00   COMMENT '订单总金额（下单时快照）',
    status       TINYINT         NOT NULL DEFAULT 0      COMMENT '0 待支付 / 1 已支付 / 2 已发货 / 3 已完成 / 4 已取消',
    pay_time     DATETIME                 DEFAULT NULL   COMMENT '支付时间，未支付为 NULL',
    deleted      TINYINT         NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user_created (user_id, created_at),
    KEY idx_status_created (status, created_at),
    KEY idx_created_at (created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='订单主表';

-- -------------------------------------------------------------
-- 7) 订单明细表 order_item
-- 设计理由：
--   - product_name / price 是「下单时的快照」：商品改名或调价后，历史订单必须保持不变，
--     所以不能只存 product_id 再去 JOIN product 取名字与价格。
--   - amount = price * quantity 冗余存储：统计销售额时不用每次都乘，也避免浮点/精度问题。
--   - idx_order_id：订单详情页按 order_id 一次性捞出所有明细，这是最高频查询。
--   - idx_product_id：统计「某商品卖了多少」（queries.sql 第 9 题）需要按商品维度反查。
--   - 为什么不建 (order_id, product_id) 唯一索引：同一订单里同一商品可能因活动拆成多行，业务不限制。
-- -------------------------------------------------------------
CREATE TABLE order_item (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id     BIGINT UNSIGNED NOT NULL                COMMENT '关联 orders.id',
    product_id   BIGINT UNSIGNED NOT NULL                COMMENT '关联 product.id',
    product_name VARCHAR(100)    NOT NULL                COMMENT '商品名快照',
    price        DECIMAL(10, 2)  NOT NULL                COMMENT '成交单价快照',
    quantity     INT             NOT NULL DEFAULT 1      COMMENT '购买数量',
    amount       DECIMAL(12, 2)  NOT NULL                COMMENT '小计 = price * quantity',
    created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_order_id (order_id),
    KEY idx_product_id (product_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='订单明细表';

-- 建表完成。下一步执行 data.sql 灌入模拟数据，再执行 queries.sql 做查询练习。
