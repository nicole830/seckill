-- 秒杀系统初始化脚本（首次启动 MySQL 时自动执行）

CREATE DATABASE IF NOT EXISTS seckill DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE seckill;
-- 关键：告诉 MySQL 客户端本脚本字节是 utf8mb4，否则中文会被双重编码成乱码
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS t_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE COMMENT '用户名',
    password_salt VARCHAR(64) NOT NULL COMMENT '密码盐',
    password_hash VARCHAR(128) NOT NULL COMMENT '密码哈希',
    nickname VARCHAR(64) COMMENT '昵称',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS t_goods (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(128) NOT NULL COMMENT '商品名',
    description VARCHAR(512) COMMENT '描述',
    price DECIMAL(10,2) NOT NULL COMMENT '价格',
    stock INT NOT NULL DEFAULT 0 COMMENT '库存',
    start_time DATETIME NOT NULL COMMENT '秒杀开始时间',
    end_time DATETIME NOT NULL COMMENT '秒杀结束时间',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_start_end (start_time, end_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

CREATE TABLE IF NOT EXISTS t_seckill_order (
    -- 主键不再用 AUTO_INCREMENT：由应用侧雪花算法生成，多实例/分库分表下依然全局唯一
    id BIGINT NOT NULL PRIMARY KEY COMMENT '雪花ID，同时作为订单号',
    order_no VARCHAR(64) NOT NULL UNIQUE COMMENT '订单号（雪花ID的十进制字符串，保留独立字段便于对外展示与换号策略）',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    goods_id BIGINT NOT NULL COMMENT '商品ID',
    goods_name VARCHAR(128) COMMENT '商品名快照',
    price DECIMAL(10,2) COMMENT '价格快照',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1已创建',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_user_goods (user_id, goods_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀订单表';

-- 种子商品数据（时间窗口放宽，保证随时可秒杀）
INSERT INTO t_goods (name, description, price, stock, start_time, end_time) VALUES
('iPhone 17 Pro Max', '旗舰手机限时秒杀', 9999.00, 100, '2020-01-01 00:00:00', '2035-01-01 00:00:00'),
('小米手环 9', '智能手环秒杀', 249.00, 200, '2020-01-01 00:00:00', '2035-01-01 00:00:00'),
('罗技 G502 鼠标', '电竞鼠标秒杀', 399.00, 50, '2020-01-01 00:00:00', '2035-01-01 00:00:00');
