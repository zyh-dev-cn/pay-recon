package com.zyh.pay.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zyh.pay.common.Result;
import com.zyh.pay.dto.CreatePayOrderRequest;
import com.zyh.pay.entity.PayOrder;
import com.zyh.pay.mapper.PayOrderMapper;
import com.zyh.pay.service.PayOrderService;
import com.zyh.pay.vo.PayResultVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/pay/orders")
public class PayOrderController {

    private final PayOrderService payOrderService;
    private final PayOrderMapper payOrderMapper;

    public PayOrderController(PayOrderService payOrderService, PayOrderMapper payOrderMapper) {
        this.payOrderService = payOrderService;
        this.payOrderMapper = payOrderMapper;
    }

    @GetMapping
    public Result<List<PayOrder>> list() {
        return Result.ok(payOrderMapper.selectList(
                new LambdaQueryWrapper<PayOrder>().orderByDesc(PayOrder::getId).last("LIMIT 50")));
    }

    @PostMapping
    public Result<PayOrder> create(@Valid @RequestBody CreatePayOrderRequest request) {
        return Result.ok(payOrderService.create(request));
    }

    @GetMapping("/{payNo}")
    public Result<PayOrder> detail(@PathVariable String payNo) {
        return Result.ok(payOrderService.getByPayNo(payNo));
    }

    @PostMapping("/{payNo}/close")
    public Result<PayOrder> close(@PathVariable String payNo) {
        return Result.ok(payOrderService.close(payNo));
    }

    @PostMapping("/{payNo}/pay")
    public Result<PayResultVO> pay(@PathVariable String payNo) {
        return Result.ok(payOrderService.pay(payNo));
    }
}
