package com.example.seckill.service;

import com.example.seckill.entity.Goods;
import com.example.seckill.repository.GoodsRepository;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 商品查询，带缓存三层防护：
 * - 缓存穿透：不存在的商品缓存空串，短 TTL
 * - 缓存击穿：缓存失效重建时加互斥锁，只让一个线程查库
 * - 缓存雪崩：TTL 加随机值，避免同时失效
 */
@Service
@RequiredArgsConstructor
public class GoodsService {

    private static final String GOODS_KEY = "seckill:goods:";
    private static final String LOCK_KEY = "seckill:goods:lock:";

    private final GoodsRepository goodsRepository;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public List<Goods> list() {
        return goodsRepository.findAll();
    }

    public Goods getById(Long id) {
        String key = GOODS_KEY + id;
        String json = redis.opsForValue().get(key);
        if (json != null) {
            // 命中缓存（含空串，表示“确实不存在”，防穿透）
            return json.isEmpty() ? null : parse(json);
        }

        String lockKey = LOCK_KEY + id;
        boolean gotLock = Boolean.TRUE.equals(
                redis.opsForValue().setIfAbsent(lockKey, "1", Duration.ofSeconds(5)));
        if (gotLock) {
            // 双重校验：拿到锁后再查一次缓存
            json = redis.opsForValue().get(key);
            if (json != null) {
                return json.isEmpty() ? null : parse(json);
            }
            Goods goods = goodsRepository.findById(id).orElse(null);
            if (goods == null) {
                redis.opsForValue().set(key, "", Duration.ofSeconds(60)); // 空值缓存
            } else {
                redis.opsForValue().set(key, toJson(goods), randomTtl());
            }
            return goods;
        }

        // 没拿到锁：稍等后重读缓存
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return goodsRepository.findById(id).orElse(null);
        }
        json = redis.opsForValue().get(key);
        return json == null ? null : (json.isEmpty() ? null : parse(json));
    }

    private Duration randomTtl() {
        // 5~7 分钟随机，缓解缓存雪崩
        long seconds = 300 + ThreadLocalRandom.current().nextInt(120);
        return Duration.ofSeconds(seconds);
    }

    private String toJson(Goods goods) {
        try {
            return objectMapper.writeValueAsString(goods);
        } catch (Exception e) {
            throw new IllegalStateException("商品序列化失败", e);
        }
    }

    private Goods parse(String json) {
        try {
            return objectMapper.readValue(json, Goods.class);
        } catch (Exception e) {
            throw new IllegalStateException("商品反序列化失败", e);
        }
    }
}
