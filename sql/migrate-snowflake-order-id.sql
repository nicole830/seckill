-- 存量库升级：t_seckill_order 主键从 AUTO_INCREMENT 改为应用生成的雪花 ID
-- 适用场景：已经用旧版 init.sql 建过表（docker volume 里的数据还在），不能重跑 init.sql 时执行本脚本。
-- 注意：只把自增属性去掉，历史数据的 id 保持原样，新订单由应用显式写入雪花 ID。

USE seckill;
SET NAMES utf8mb4;

ALTER TABLE t_seckill_order
    MODIFY COLUMN id BIGINT NOT NULL COMMENT '雪花ID，同时作为订单号';

-- order_no 改成雪花 ID 的十进制字符串（19 位），旧值（32 位 UUID）仍然兼容 VARCHAR(64)
-- 不需要数据迁移：唯一索引对两种格式都生效。

-- 验证
-- SHOW CREATE TABLE t_seckill_order;
