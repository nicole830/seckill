# 秒杀系统（Seckill）

一个用于学习和面试的精简秒杀后端项目，完整串起 **Redis 缓存 / 分布式锁、RabbitMQ 削峰、Sentinel 限流熔断、JWT 鉴权、MySQL 原子扣库存**，并自带压测脚本验证「不超卖」。

## 技术栈

| 组件 | 用途 |
|---|---|
| Java 21 + Spring Boot 4.0.10 | 主框架 |
| MySQL 8（JdbcTemplate 原生 SQL） | 持久化，SQL 直观可读 |
| Redis 7 | 缓存、预减库存、防重、幂等 |
| RabbitMQ 3.13 | 异步削峰、解耦 |
| Sentinel 1.8.8 | QPS 限流 + 异常比例熔断降级 |
| JWT（jjwt 0.12） | 无状态登录鉴权 |
| 雪花算法（自研 64 位） | 订单 ID / 订单号，多实例下全局唯一且趋势递增 |

## 目录结构

```
seckill/
├── docker-compose.yml          # MySQL + Redis + RabbitMQ
├── sql/init.sql                # 建表 + 种子商品
├── sql/migrate-snowflake-order-id.sql  # 存量库升级：订单主键改为雪花 ID
├── scripts/load-test.ps1       # 并发压测脚本
└── src/main/java/com/example/seckill/
    ├── config/                 # RabbitMQ / Web拦截器 / Sentinel规则
    ├── controller/             # 登录、商品、秒杀、订单
    ├── service/                # 业务：秒杀核心流程
    ├── mq/SeckillConsumer.java # MQ 消费者，异步落库
    ├── repository/             # 数据访问（JdbcTemplate）
    ├── interceptor/            # JWT 鉴权拦截器
    ├── util/                   # JWT、密码加盐哈希
    └── DataInitializer.java    # 启动初始化演示数据
```

## 快速开始

1. 前置：安装并**启动 Docker Desktop**。
2. 启动中间件（首次会自动拉镜像并建表）：

   ```powershell
   docker compose up -d
   ```

3. 启动应用（首次自动下载 Maven 与依赖，较慢）：

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

4. 默认演示账号：`demo / 123456`。
5. 浏览器打开 Swagger UI 调试接口：`http://localhost:8080/swagger-ui.html`
   （需要鉴权的秒杀/订单接口，先点右上角 `Authorize`，粘贴登录返回的 token）

## 接口

| 方法 | 路径 | 说明 | 鉴权 |
|---|---|---|---|
| POST | /api/auth/register | 注册（返回 token） | 否 |
| POST | /api/auth/login | 登录（返回 token） | 否 |
| GET | /api/goods | 商品列表 | 否 |
| GET | /api/goods/{id} | 商品详情（带缓存） | 否 |
| POST | /api/seckill/{goodsId} | 秒杀下单 | 是 |
| GET | /api/orders | 我的订单 | 是 |

调用示例（PowerShell）：

```powershell
# 登录拿 token
$r = Invoke-RestMethod -Uri http://localhost:8080/api/auth/login -Method Post `
  -ContentType "application/json" -Body '{"username":"demo","password":"123456"}'
$token = $r.data.token

# 秒杀商品 1
Invoke-RestMethod -Uri http://localhost:8080/api/seckill/1 -Method Post `
  -Headers @{ Authorization = "Bearer $token" }

# 查看我的订单
Invoke-RestMethod -Uri http://localhost:8080/api/orders -Method Get `
  -Headers @{ Authorization = "Bearer $token" }
```

## 核心设计（面试点 → 代码位置）

| 技术点 | 说明 | 位置 |
|---|---|---|
| 缓存穿透 | 不存在的商品缓存空串，短 TTL | `GoodsService` |
| 缓存击穿 | 重建时加 Redis 互斥锁，只让一个线程查库 | `GoodsService` |
| 缓存雪崩 | TTL 加随机值，避免同时失效 | `GoodsService` |
| 原子预减库存 | Redis Lua 脚本 `get→判断→decr` 原子执行，快速失败不打 DB | `SeckillService` |
| 防重复下单 | 用户+商品维度的 SETNX，10 分钟 TTL | `SeckillService` |
| MQ 削峰 | 下单请求投递 MQ，消费者异步落库 | `SeckillService` / `SeckillConsumer` |
| 雪花 ID | 订单主键与订单号由 `SnowflakeIdGenerator` 生成：41 位时间戳 + 5 位机房 + 5 位机器 + 12 位序列，趋势递增、多实例不撞号 | `SnowflakeIdGenerator` |
| 消息幂等 | Redis 去重 + DB 唯一键双保险 | `SeckillConsumer` |
| 防超卖 | SQL `UPDATE ... WHERE stock > 0` 原子扣减 | `GoodsRepository.deductStock` |
| 限流熔断 | Sentinel QPS 限流 + 异常比例熔断降级 | `SentinelConfig` |
| JWT 鉴权 | 无状态 token，拦截器统一校验 | `JwtUtil` / `JwtInterceptor` |

## 压测

```powershell
# 注册 200 个用户并发抢购商品 1（限流 100 QPS，可观察限流/售罄）
.\scripts\load-test.ps1 -Users 200 -GoodsId 1 -Throttle 50
```

脚本会输出「成功受理 / 限流 / 售罄」的数量。压测后验证不超卖：

```sql
SELECT stock FROM t_goods WHERE id = 1;              -- 应为 0
SELECT COUNT(*) FROM t_seckill_order;                -- 应等于初始库存 100，不超过
```

## 说明

- 密码采用「随机盐 + SHA-256」讲清原理；生产建议换 BCrypt/Argon2。
- 演示用 JWT 密钥在 `application.yml`，生产务必更换。
- 订单主键走雪花 ID（19 位），超过 JS `Number` 安全范围，接口已把 `id` 序列化成字符串返回；多实例部署时每个实例要用 `SNOWFLAKE_WORKER_ID`（0~31）区分机器号。
- 已经用旧版 `init.sql` 建过表的环境，执行一次 `sql/migrate-snowflake-order-id.sql` 去掉订单主键的自增属性即可，历史数据不用迁。
- `DataInitializer` 每次启动会清空 `seckill:*` 缓存并重载库存，方便反复演示。
- 项目刻意使用 JdbcTemplate + 原生 SQL，方便看清每条 SQL 的索引与原子性；可按需替换为 MyBatis/JPA。
