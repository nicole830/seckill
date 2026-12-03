package com.example.seckill.controller;

import com.example.seckill.dto.ApiResult;
import com.example.seckill.dto.SeckillResult;
import com.example.seckill.service.SeckillService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/seckill")
@RequiredArgsConstructor
public class SeckillController {

    private final SeckillService seckillService;

    @PostMapping("/{goodsId}")
    public ApiResult<SeckillResult> seckill(@RequestAttribute("userId") Long userId,
                                            @PathVariable Long goodsId) {
        return seckillService.seckill(userId, goodsId);
    }
}
