package com.example.seckill;

import com.example.seckill.entity.Goods;
import com.example.seckill.entity.User;
import com.example.seckill.repository.GoodsRepository;
import com.example.seckill.repository.UserRepository;
import com.example.seckill.util.PasswordUtil;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;

/**
 * 启动时初始化演示数据：默认账号 + 商品缓存 + 库存写入 Redis。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private static final String STOCK_KEY = "seckill:stock:";
    private static final String GOODS_KEY = "seckill:goods:";

    private final UserRepository userRepository;
    private final GoodsRepository goodsRepository;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    @Override
    public void run(ApplicationArguments args) {
        try {
            // 清理旧的秒杀相关 key，保证每次启动都是干净的演示环境
            Set<String> keys = redis.keys("seckill:*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }

            // 默认演示账号 demo / 123456
            if (userRepository.findByUsername("demo").isEmpty()) {
                String salt = PasswordUtil.newSalt();
                String hash = PasswordUtil.hash("123456", salt);
                userRepository.insert(User.builder()
                        .username("demo")
                        .passwordSalt(salt)
                        .passwordHash(hash)
                        .nickname("演示用户")
                        .build());
            }

            // 商品缓存 + 库存加载到 Redis
            for (Goods goods : goodsRepository.findAll()) {
                redis.opsForValue().set(STOCK_KEY + goods.getId(), String.valueOf(goods.getStock()));
                redis.opsForValue().set(GOODS_KEY + goods.getId(),
                        objectMapper.writeValueAsString(goods), Duration.ofMinutes(30));
            }
        } catch (Exception e) {
            // 中间件未就绪时不阻断启动
            log.warn("初始化数据失败（请确认 MySQL/Redis 已启动）：{}", e.getMessage());
        }
    }
}
