package com.example.seckill.dto;

/**
 * 秒杀下单消息，投递到 RabbitMQ 队列，由消费者异步落库。
 *
 * <p>orderId 由生产端用雪花算法生成：既是订单主键，也作为订单号和幂等键，
 * 保证「同一条消息重复投递」时两次落库撞的是同一个唯一键。
 */
public record SeckillMessage(Long orderId, Long userId, Long goodsId) {
}
