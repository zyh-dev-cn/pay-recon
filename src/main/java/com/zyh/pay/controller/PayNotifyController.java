package com.zyh.pay.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyh.pay.dto.PayNotifyRequest;
import com.zyh.pay.service.PayNotifyService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pay/notify")
public class PayNotifyController {

    private final PayNotifyService payNotifyService;
    private final ObjectMapper objectMapper;

    public PayNotifyController(PayNotifyService payNotifyService, ObjectMapper objectMapper) {
        this.payNotifyService = payNotifyService;
        this.objectMapper = objectMapper;
    }

    /**
     * 渠道回调入口。真实渠道约定：处理成功必须返回纯文本 success，否则会持续重发。
     */
    @PostMapping("/{channel}")
    public String notify(@PathVariable String channel, @RequestBody PayNotifyRequest request) throws Exception {
        payNotifyService.handle(request, objectMapper.writeValueAsString(request));
        return "success";
    }
}
