package com.example.seckill.dto;

/**
 * 秒杀下单消息，投递到 RabbitMQ 队列，由消费者异步落库。
 */
public record SeckillMessage(String orderNo, Long userId, Long goodsId) {
}
