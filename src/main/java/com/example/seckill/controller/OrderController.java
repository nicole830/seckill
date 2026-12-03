package com.example.seckill.controller;

import com.example.seckill.dto.ApiResult;
import com.example.seckill.entity.SeckillOrder;
import com.example.seckill.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @GetMapping
    public ApiResult<List<SeckillOrder>> myOrders(@RequestAttribute("userId") Long userId) {
        return ApiResult.ok(orderService.myOrders(userId));
    }
}
