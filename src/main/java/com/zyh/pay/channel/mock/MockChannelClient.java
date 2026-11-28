package com.zyh.pay.channel.mock;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zyh.pay.channel.ChannelSignUtil;
import com.zyh.pay.channel.ChannelTrade;
import com.zyh.pay.channel.PayChannelClient;
import com.zyh.pay.common.BizException;
import com.zyh.pay.dto.PayNotifyRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class MockChannelClient implements PayChannelClient {

    private static final Logger log = LoggerFactory.getLogger(MockChannelClient.class);
    private static final String CALLBACK_URL = "http://localhost:8083/api/pay/notify/mock";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final MockChannelTradeMapper tradeMapper;
    private final RestTemplate restTemplate;
    private final ScheduledExecutorService executor = Executors.newScheduledThreadPool(2);
    private final AtomicLong seq = new AtomicLong();

    public MockChannelClient(MockChannelTradeMapper tradeMapper, RestTemplate restTemplate) {
        this.tradeMapper = tradeMapper;
        this.restTemplate = restTemplate;
    }

    @Override
    public String channelCode() {
        return MockChannelConstants.CHANNEL_CODE;
    }

    @Override
    public ChannelTrade createTrade(String payNo, Long amount) {
        MockChannelTrade trade = new MockChannelTrade();
        trade.setChannelTradeNo("CH" + LocalDateTime.now().format(FORMATTER) + seq.incrementAndGet());
        trade.setPayNo(payNo);
        trade.setAmount(amount);
        trade.setStatus("WAITING");
        trade.setCreateTime(LocalDateTime.now());
        tradeMapper.insert(trade);
        return toDto(trade);
    }

    @Override
    public ChannelTrade queryTrade(String channelTradeNo) {
        MockChannelTrade trade = find(channelTradeNo);
        return trade == null ? null : toDto(trade);
    }

    /**
     * 模拟用户在渠道完成支付。
     *
     * @param simulate NORMAL 正常回调 / DUP 重复回调 / LOST 回调丢失 / AMOUNT_TAMPER 金额被篡改
     */
    public void triggerPay(String channelTradeNo, String simulate) {
        MockChannelTrade trade = find(channelTradeNo);
        if (trade == null) {
            throw new BizException(4044, "渠道交易不存在：" + channelTradeNo);
        }
        if ("SUCCESS".equals(trade.getStatus())) {
            throw new BizException(4045, "该渠道交易已支付");
        }
        trade.setStatus("SUCCESS");
        trade.setPayTime(LocalDateTime.now());
        tradeMapper.updateById(trade);

        ChannelTrade dto = toDto(trade);
        switch (simulate == null ? "NORMAL" : simulate.toUpperCase()) {
            case "LOST" -> log.info("模拟回调丢失，不发送通知 channelTradeNo={}", channelTradeNo);
            case "DUP" -> {
                PayNotifyRequest request = buildRequest(dto);
                send(request, 300);
                send(request, 800);
            }
            case "AMOUNT_TAMPER" -> send(buildRequestWithAmount(dto, dto.getAmount() + 1), 300);
            default -> send(buildRequest(dto), 300);
        }
    }

    /**
     * 构造一条「渠道有、本地没有」的账单，用于演示对账的 CHANNEL_ONLY 差异。
     */
    public String injectBill(long amount) {
        MockChannelTrade trade = new MockChannelTrade();
        trade.setChannelTradeNo("CH" + LocalDateTime.now().format(FORMATTER) + seq.incrementAndGet());
        trade.setPayNo("EXTERNAL-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        trade.setAmount(amount);
        trade.setStatus("SUCCESS");
        trade.setCreateTime(LocalDateTime.now());
        trade.setPayTime(LocalDateTime.now());
        tradeMapper.insert(trade);
        log.info("已注入渠道单边账单 channelTradeNo={} amount={}", trade.getChannelTradeNo(), amount);
        return trade.getChannelTradeNo();
    }

    /**
     * 篡改渠道侧金额，用于演示对账的 AMOUNT_MISMATCH 差异。
     */
    public void tamperAmount(String channelTradeNo, long amount) {
        MockChannelTrade trade = find(channelTradeNo);
        if (trade == null) {
            throw new BizException(4044, "渠道交易不存在：" + channelTradeNo);
        }
        trade.setAmount(amount);
        tradeMapper.updateById(trade);
        log.info("已篡改渠道金额 channelTradeNo={} amount={}", channelTradeNo, amount);
    }

    private MockChannelTrade find(String channelTradeNo) {
        return tradeMapper.selectOne(new LambdaQueryWrapper<MockChannelTrade>()
                .eq(MockChannelTrade::getChannelTradeNo, channelTradeNo));
    }

    private ChannelTrade toDto(MockChannelTrade trade) {
        ChannelTrade dto = new ChannelTrade();
        dto.setChannelTradeNo(trade.getChannelTradeNo());
        dto.setPayNo(trade.getPayNo());
        dto.setAmount(trade.getAmount());
        dto.setStatus(trade.getStatus());
        dto.setCreateTime(trade.getCreateTime());
        dto.setPayTime(trade.getPayTime());
        return dto;
    }

    private PayNotifyRequest buildRequest(ChannelTrade trade) {
        return buildRequestWithAmount(trade, trade.getAmount());
    }

    private PayNotifyRequest buildRequestWithAmount(ChannelTrade trade, Long amount) {
        PayNotifyRequest request = new PayNotifyRequest();
        request.setNotifyId("NT" + UUID.randomUUID().toString().replace("-", ""));
        request.setPayNo(trade.getPayNo());
        request.setChannelTradeNo(trade.getChannelTradeNo());
        request.setAmount(amount);
        request.setStatus("SUCCESS");
        request.setTimestamp(System.currentTimeMillis() / 1000);
        request.setNonce(UUID.randomUUID().toString().replace("-", ""));
        String content = ChannelSignUtil.buildContent(request.getPayNo(), request.getChannelTradeNo(),
                request.getAmount(), request.getStatus(), request.getTimestamp(), request.getNonce());
        request.setSign(ChannelSignUtil.sign(MockChannelConstants.SECRET, content));
        return request;
    }

    private void send(PayNotifyRequest request, long delayMillis) {
        executor.schedule(() -> {
            try {
                String resp = restTemplate.postForObject(CALLBACK_URL, request, String.class);
                log.info("渠道回调已发送 notifyId={} 响应={}", request.getNotifyId(), resp);
            } catch (Exception e) {
                log.error("渠道回调失败 notifyId={}", request.getNotifyId(), e);
            }
        }, delayMillis, TimeUnit.MILLISECONDS);
    }
}
