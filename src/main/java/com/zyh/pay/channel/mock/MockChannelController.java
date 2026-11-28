package com.zyh.pay.channel.mock;

import com.zyh.pay.channel.ChannelTrade;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 模拟渠道方的接口。真实环境中这些接口在支付宝/微信的服务器上。
 */
@RestController
@RequestMapping("/mock-channel")
public class MockChannelController {

    private final MockChannelClient mockChannelClient;

    public MockChannelController(MockChannelClient mockChannelClient) {
        this.mockChannelClient = mockChannelClient;
    }

    @GetMapping("/trades/{channelTradeNo}")
    public ChannelTrade query(@PathVariable String channelTradeNo) {
        return mockChannelClient.queryTrade(channelTradeNo);
    }

    @PostMapping("/trades/{channelTradeNo}/pay")
    public Map<String, Object> pay(@PathVariable String channelTradeNo,
                                   @RequestParam(defaultValue = "NORMAL") String simulate) {
        mockChannelClient.triggerPay(channelTradeNo, simulate);
        return Map.of("channelTradeNo", channelTradeNo, "simulate", simulate, "result", "accepted");
    }

    @PostMapping("/bills/inject")
    public Map<String, Object> injectBill(@RequestParam long amount) {
        String channelTradeNo = mockChannelClient.injectBill(amount);
        return Map.of("channelTradeNo", channelTradeNo, "amount", amount);
    }

    @PostMapping("/trades/{channelTradeNo}/tamper")
    public Map<String, Object> tamper(@PathVariable String channelTradeNo, @RequestParam long amount) {
        mockChannelClient.tamperAmount(channelTradeNo, amount);
        return Map.of("channelTradeNo", channelTradeNo, "amount", amount, "result", "tampered");
    }
}
