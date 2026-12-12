package com.example.seckill.entity;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SeckillOrderJsonTest {

    @Test
    void snowflakeIdIsSerializedAsStringForJavaScriptClients() {
        SeckillOrder order = SeckillOrder.builder()
                .id(1958839472600000001L)
                .orderNo("1958839472600000001")
                .userId(1L)
                .goodsId(1L)
                .status(1)
                .build();

        String json = JsonMapper.builder().build().writeValueAsString(order);

        assertTrue(json.contains("\"id\":\"1958839472600000001\""),
                "雪花 ID 必须序列化为字符串，避免前端 JS 精度丢失：" + json);
    }
}
