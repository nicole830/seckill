package com.example.seckill.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillOrder {

    /**
     * 雪花 ID（19 位），超过 JS Number 的安全整数范围，序列化成字符串返回，避免前端精度丢失。
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String orderNo;
    private Long userId;
    private Long goodsId;
    private String goodsName;
    private BigDecimal price;
    private Integer status;
    private LocalDateTime createdAt;
}
