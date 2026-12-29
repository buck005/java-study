-- ============================================================================
-- 初始化数据：10 条测试用户，应用启动时自动执行一次
--
-- 【观察点】
-- 1. 语法是标准的多行 INSERT：MySQL 与 H2 都支持。单行插入 10 次也能跑，但多行更快也更清晰。
-- 2. 没有写 created_at：让表上的 DEFAULT CURRENT_TIMESTAMP 生效。
--    如果这里显式写 CURRENT_TIMESTAMP，H2 也能执行，但十行数据的时间会完全一样，看不出排序效果。
--    为了演示分页按 id 排序，本项目干脆不关心时间，全部取默认值。
-- 3. 没有写 id：自增列由数据库生成。★ 不要手写 id，否则下次自增会从最大值继续，
--    一旦手写的 id 与自增值撞车，插入就会主键冲突。
-- 4. name 有唯一约束，所以这 10 个名字不能重复；想加数据时先检查名字。
-- 5. 重复启动会不会插两遍？H2 内存库重启就是空库，schema.sql 先 DROP 再 CREATE，所以不会。
--    换成 MySQL 时要注意：data.sql 每次启动都会跑，脚本必须保证幂等（或把 mode 改成 embedded）。
-- ============================================================================

INSERT INTO users (name, email, age, status) VALUES
('张伟',   'zhangwei@example.com',   28, 1),
('李娜',   'lina@example.com',       24, 1),
('王强',   'wangqiang@example.com',  35, 1),
('刘洋',   'liuyang@example.com',    31, 0),
('陈静',   'chenjing@example.com',   27, 1),
('杨帆',   'yangfan@example.com',    22, 1),
('赵敏',   'zhaomin@example.com',    40, 1),
('周杰',   'zhoujie@example.com',    33, 0),
('吴磊',   'wulei@example.com',      29, 1),
('郑爽',   'zhengshuang@example.com',26, 1);
