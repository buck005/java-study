-- ============================================================================
-- 建表脚本：应用启动时由 spring.sql.init 自动执行（见 application.yml 的 spring.sql.init）
--
-- 【观察点】
-- 1. 表名用 users 而不是 user：user 是 SQL 标准里的保留字（H2/PostgreSQL 会报语法错误），
--    表名带 s 是最省事的规避方式；如果非要用 user，就得每次写 "user" 加引号。
-- 2. DROP TABLE IF EXISTS：H2 内存库每次启动都是全新的，这句其实多余，
--    但换成 MySQL 反复启动时它能让脚本可重复执行（幂等），属于好习惯。
-- 3. ★ 只使用 H2(MODE=MySQL) 与 MySQL 的交集语法：
--      可用：AUTO_INCREMENT、DEFAULT CURRENT_TIMESTAMP、VARCHAR、INT、TIMESTAMP
--      禁用：ENGINE=InnoDB、COMMENT '...'（H2 不支持列注释语法）、
--            ON DUPLICATE KEY UPDATE、INSERT IGNORE、UNSIGNED
-- 4. 字符集：H2 是 Unicode 的，不需要 CHARACTER SET utf8mb4；MySQL 里建议显式指定。
-- 5. 约束命名（uk_users_name）便于报错定位：唯一键冲突时异常信息里会带上约束名。
-- ============================================================================

DROP TABLE IF EXISTS users;

CREATE TABLE users (
    -- BIGINT 而不是 INT：用户量上限差别是 21 亿 vs 9 亿亿；配合自增做主键
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(50)  NOT NULL,
    email      VARCHAR(100) NOT NULL,
    age        INT          NOT NULL,
    -- 状态：1 = 正常，0 = 禁用。用 INT 而不是 BOOLEAN，方便以后扩展更多状态
    status     INT          NOT NULL DEFAULT 1,
    -- 创建时间由数据库负责填写，应用不传（所以 insert 语句里没有这一列）
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- 唯一约束：并发下"两个人同时注册同一个名字"只能靠它兜住，应用层的查重只是友好提示
    CONSTRAINT uk_users_name UNIQUE (name)
);

-- 常用查询的索引：按状态筛选 + 按创建时间排序
CREATE INDEX idx_users_status ON users (status);
CREATE INDEX idx_users_created_at ON users (created_at);
