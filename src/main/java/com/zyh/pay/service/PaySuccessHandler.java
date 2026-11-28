package com.zyh.pay.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyh.pay.common.BizException;
import com.zyh.pay.entity.PayOrder;
import com.zyh.pay.enums.PayStatus;
import com.zyh.pay.mapper.PayOrderMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 「支付成功」的统一处理入口。
 * 回调通知和主动查单补偿都走这里，保证状态迁移只有一份实现。
 * 状态变更、记账、消息落库在同一事务内，避免「单成功了但账没记/消息没发」。
 */
@Service
public class PaySuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(PaySuccessHandler.class);

    private final PayOrderMapper payOrderMapper;
    private final LedgerService ledgerService;
    private final LocalMessageService localMessageService;
    private final ObjectMapper objectMapper;

    public PaySuccessHandler(PayOrderMapper payOrderMapper,
                             LedgerService ledgerService,
                             LocalMessageService localMessageService,
                             ObjectMapper objectMapper) {
        this.payOrderMapper = payOrderMapper;
        this.ledgerService = ledgerService;
        this.localMessageService = localMessageService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void markSuccess(String payNo, String channelTradeNo, String source) {
        PayOrder order = payOrderMapper.selectOne(
                new LambdaQueryWrapper<PayOrder>().eq(PayOrder::getPayNo, payNo));
        if (order == null) {
            throw new BizException(404, "支付单不存在：" + payNo);
        }

        PayStatus from = PayStatus.valueOf(order.getStatus());
        if (from == PayStatus.SUCCESS) {
            // 幂等分支：顺手补记一次账，覆盖「先成功、后上线记账」的历史单
            ledgerService.recordPaySuccess(payNo, order.getAmount());
            log.info("[{}] 支付单已是成功状态，幂等返回 payNo={}", source, payNo);
            return;
        }
        if (!from.canTransitionTo(PayStatus.SUCCESS)) {
            throw new BizException(4003, "当前状态 [" + from + "] 不允许变更为 SUCCESS");
        }

        int affected = payOrderMapper.updateStatusWithTradeNo(payNo, from.name(),
                PayStatus.SUCCESS.name(), channelTradeNo);
        if (affected == 0) {
            PayOrder latest = payOrderMapper.selectOne(
                    new LambdaQueryWrapper<PayOrder>().eq(PayOrder::getPayNo, payNo));
            if (latest != null && PayStatus.SUCCESS.name().equals(latest.getStatus())) {
                ledgerService.recordPaySuccess(payNo, latest.getAmount());
                return;
            }
            throw new BizException(4002, "状态已发生变化，请重试");
        }

        ledgerService.recordPaySuccess(payNo, order.getAmount());
        // 消息与状态变更同事务：只要状态改成功，消息一定「已登记待发送」
        localMessageService.savePending(payNo, buildPayload(order, channelTradeNo));
        log.info("[{}] 支付成功 payNo={} channelTradeNo={}", source, payNo, channelTradeNo);
    }

    private String buildPayload(PayOrder order, String channelTradeNo) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payNo", order.getPayNo());
        payload.put("amount", order.getAmount());
        payload.put("channel", order.getChannel());
        payload.put("channelTradeNo", channelTradeNo);
        payload.put("successTime", LocalDateTime.now().toString());
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new BizException(5003, "消息体序列化失败");
        }
    }
}
