package com.example.seckill.service;

import com.example.seckill.entity.SeckillOrder;
import com.example.seckill.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;

    public List<SeckillOrder> myOrders(Long userId) {
        return orderRepository.findByUserId(userId);
    }
}
