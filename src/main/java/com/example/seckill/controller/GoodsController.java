package com.example.seckill.controller;

import com.example.seckill.dto.ApiResult;
import com.example.seckill.entity.Goods;
import com.example.seckill.service.GoodsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/goods")
@RequiredArgsConstructor
public class GoodsController {

    private final GoodsService goodsService;

    @GetMapping
    public ApiResult<List<Goods>> list() {
        return ApiResult.ok(goodsService.list());
    }

    @GetMapping("/{id}")
    public ApiResult<Goods> detail(@PathVariable Long id) {
        return ApiResult.ok(goodsService.getById(id));
    }
}
