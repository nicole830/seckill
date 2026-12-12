package com.example.seckill.service;

import com.alibaba.csp.sentinel.Entry;
import com.alibaba.csp.sentinel.SphU;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.example.seckill.config.RabbitMqConfig;
import com.example.seckill.dto.ApiResult;
import com.example.seckill.dto.SeckillMessage;
import com.example.seckill.dto.SeckillResult;
import com.example.seckill.entity.Goods;
import com.example.seckill.util.SnowflakeIdGenerator;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 秒杀核心流程：
 * 1. Sentinel 限流/熔断
 * 2. 校验秒杀时间
 * 3. Redis 防重复下单
 * 4. Redis Lua 原子预减库存
 * 5. 投递 MQ 异步落库
 */
@Service
@RequiredArgsConstructor
public class SeckillService {

    private static final String STOCK_KEY = "seckill:stock:";
    private static final String DEDUP_KEY = "seckill:dedup:";

    /**
     * 原子预减库存：key 不存在返回 -1，库存不足返回 -2，否则返回扣减后的剩余数量。
     */
    private static final DefaultRedisScript<Long> PRE_DEDUCT = new DefaultRedisScript<>(
            "local stock = redis.call('get', KEYS[1]);" +
            "if not stock then return -1 end;" +
            "if tonumber(stock) <= 0 then return -2 end;" +
            "return redis.call('decr', KEYS[1]);",
            Long.class);

    private final GoodsService goodsService;
    private final StringRedisTemplate redis;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final SnowflakeIdGenerator idGenerator;

    public ApiResult<SeckillResult> seckill(Long userId, Long goodsId) {
        Entry entry = null;
        try {
            entry = SphU.entry("seckill");
        } catch (BlockException e) {
            // 命中限流或熔断，直接降级返回
            return ApiResult.fail(429, "系统繁忙，请稍后再试");
        }
        try {
            Goods goods = goodsService.getById(goodsId);
            if (goods == null) {
                return ApiResult.fail("商品不存在");
            }
            LocalDateTime now = LocalDateTime.now();
            if (now.isBefore(goods.getStartTime()) || now.isAfter(goods.getEndTime())) {
                return ApiResult.fail("不在秒杀时间内");
            }

            // 防重复下单：同一用户同一商品 10 分钟内只允许一次
            String dedupKey = DEDUP_KEY + goodsId + ":" + userId;
            Boolean first = redis.opsForValue().setIfAbsent(dedupKey, "1", Duration.ofMinutes(10));
            if (!Boolean.TRUE.equals(first)) {
                return ApiResult.fail("请勿重复抢购");
            }

            // Redis 原子预减库存（快速失败，不打 DB）
            Long remain = redis.execute(PRE_DEDUCT, List.of(STOCK_KEY + goodsId));
            if (remain == null || remain < 0) {
                redis.delete(dedupKey);
                return ApiResult.fail("已售罄");
            }

            // 投递 MQ 异步创建订单，实现削峰解耦
            // 订单号在这里就用雪花 ID 定好：后续 DB 落库、幂等去重都认这一个标识
            long orderId = idGenerator.nextId();
            String orderNo = Long.toString(orderId);
            try {
                String json = objectMapper.writeValueAsString(
                        new SeckillMessage(orderId, userId, goodsId));
                rabbitTemplate.convertAndSend(
                        RabbitMqConfig.SECKILL_EXCHANGE,
                        RabbitMqConfig.SECKILL_ROUTING_KEY,
                        json);
            } catch (Exception e) {
                // 发送失败：补偿回滚预减的库存与去重标记
                redis.opsForValue().increment(STOCK_KEY + goodsId);
                redis.delete(dedupKey);
                return ApiResult.fail("下单失败，请重试");
            }

            return ApiResult.ok(new SeckillResult(orderNo, "抢购请求已受理，订单处理中"));
        } finally {
            if (entry != null) {
                entry.exit();
            }
        }
    }
}
