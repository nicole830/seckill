package com.example.seckill.mq;

import com.example.seckill.config.RabbitMqConfig;
import com.example.seckill.dto.SeckillMessage;
import com.example.seckill.entity.Goods;
import com.example.seckill.entity.SeckillOrder;
import com.example.seckill.repository.GoodsRepository;
import com.example.seckill.repository.OrderRepository;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 秒杀订单消费者：从 MQ 拉取消息后，原子扣减 DB 库存并创建订单。
 */
@Component
@RequiredArgsConstructor
public class SeckillConsumer {

    private static final String CONSUMED_KEY = "seckill:consumed:";

    private final StringRedisTemplate redis;
    private final GoodsRepository goodsRepository;
    private final OrderRepository orderRepository;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitMqConfig.SECKILL_QUEUE)
    public void onMessage(String json) {
        SeckillMessage msg;
        try {
            msg = objectMapper.readValue(json, SeckillMessage.class);
        } catch (Exception e) {
            return; // 无法解析的消息直接丢弃
        }

        // 老格式消息（没有雪花 orderId）无法幂等落库，直接丢弃
        if (msg.orderId() == null) {
            return;
        }
        String orderNo = Long.toString(msg.orderId());

        // 幂等第一层：Redis 去重，防止重复消费
        String idemKey = CONSUMED_KEY + orderNo;
        Boolean first = redis.opsForValue().setIfAbsent(idemKey, "1", Duration.ofHours(24));
        if (!Boolean.TRUE.equals(first)) {
            return;
        }

        // 幂等第二层：DB 唯一键兜底
        if (orderRepository.existsByOrderNo(orderNo)) {
            return;
        }

        // 扣减真实库存（SQL 带 stock > 0 条件，原子防超卖）
        int updated = goodsRepository.deductStock(msg.goodsId());
        if (updated == 0) {
            return;
        }

        Goods goods = goodsRepository.findById(msg.goodsId()).orElse(null);
        SeckillOrder order = SeckillOrder.builder()
                .id(msg.orderId())
                .orderNo(orderNo)
                .userId(msg.userId())
                .goodsId(msg.goodsId())
                .goodsName(goods == null ? "" : goods.getName())
                .price(goods == null ? null : goods.getPrice())
                .status(1)
                .build();
        orderRepository.insert(order);
    }
}
