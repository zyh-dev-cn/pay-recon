package com.zyh.pay.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zyh.pay.channel.ChannelTrade;
import com.zyh.pay.channel.PayChannelClient;
import com.zyh.pay.common.BizException;
import com.zyh.pay.config.PayProperties;
import com.zyh.pay.dto.CreatePayOrderRequest;
import com.zyh.pay.entity.PayOrder;
import com.zyh.pay.enums.PayStatus;
import com.zyh.pay.mapper.PayOrderMapper;
import com.zyh.pay.service.PayOrderService;
import com.zyh.pay.vo.PayResultVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class PayOrderServiceImpl implements PayOrderService {

    private static final DateTimeFormatter NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final PayOrderMapper payOrderMapper;
    private final PayChannelClient payChannelClient;
    private final PayProperties properties;

    public PayOrderServiceImpl(PayOrderMapper payOrderMapper,
                               PayChannelClient payChannelClient,
                               PayProperties properties) {
        this.payOrderMapper = payOrderMapper;
        this.payChannelClient = payChannelClient;
        this.properties = properties;
    }

    @Override
    public PayOrder create(CreatePayOrderRequest request) {
        PayOrder exist = getByBizOrder(request.getAppId(), request.getBizOrderNo());
        if (exist != null) {
            return exist;
        }

        LocalDateTime now = LocalDateTime.now();
        PayOrder order = new PayOrder();
        order.setPayNo(generatePayNo());
        order.setBizOrderNo(request.getBizOrderNo());
        order.setAppId(request.getAppId());
        order.setAmount(request.getAmount());
        order.setChannel(request.getChannel());
        order.setStatus(PayStatus.INIT.name());
        order.setExpireTime(now.plusMinutes(properties.getOrderExpireMinutes()));
        order.setVersion(0);
        order.setCreateTime(now);
        order.setUpdateTime(now);

        try {
            payOrderMapper.insert(order);
        } catch (DuplicateKeyException e) {
            // 并发下两个请求同时创建，唯一索引兜底：返回先落库的那一笔
            return getByBizOrder(request.getAppId(), request.getBizOrderNo());
        }
        return order;
    }

    @Override
    public PayOrder getByPayNo(String payNo) {
        PayOrder order = payOrderMapper.selectOne(
                new LambdaQueryWrapper<PayOrder>().eq(PayOrder::getPayNo, payNo));
        if (order == null) {
            throw new BizException(404, "支付单不存在：" + payNo);
        }
        return order;
    }

    @Override
    public PayOrder close(String payNo) {
        PayOrder order = getByPayNo(payNo);
        PayStatus from = PayStatus.valueOf(order.getStatus());

        if (!from.canTransitionTo(PayStatus.CLOSED)) {
            throw new BizException(4001, "当前状态 [" + from + "] 不允许关闭");
        }

        int affected = payOrderMapper.updateStatus(payNo, from.name(), PayStatus.CLOSED.name());
        if (affected == 0) {
            throw new BizException(4002, "状态已发生变化，请刷新后重试");
        }
        return getByPayNo(payNo);
    }

    @Override
    public PayResultVO pay(String payNo) {
        PayOrder order = getByPayNo(payNo);
        PayStatus from = PayStatus.valueOf(order.getStatus());
        if (!from.canTransitionTo(PayStatus.PAYING)) {
            throw new BizException(4001, "当前状态 [" + from + "] 不允许发起支付");
        }

        ChannelTrade trade = payChannelClient.createTrade(order.getPayNo(), order.getAmount());

        int affected = payOrderMapper.updateStatusWithTradeNo(
                payNo, PayStatus.INIT.name(), PayStatus.PAYING.name(), trade.getChannelTradeNo());
        if (affected == 0) {
            throw new BizException(4002, "状态已发生变化，请刷新后重试");
        }

        String payUrl = "http://localhost:8083/mock-channel/trades/" + trade.getChannelTradeNo() + "/pay";
        return new PayResultVO(payNo, trade.getChannelTradeNo(), payUrl, PayStatus.PAYING.name());
    }

    private PayOrder getByBizOrder(String appId, String bizOrderNo) {
        return payOrderMapper.selectOne(new LambdaQueryWrapper<PayOrder>()
                .eq(PayOrder::getAppId, appId)
                .eq(PayOrder::getBizOrderNo, bizOrderNo));
    }

    private String generatePayNo() {
        String ts = LocalDateTime.now().format(NO_FORMATTER);
        int rnd = ThreadLocalRandom.current().nextInt(1000, 10000);
        return "P" + ts + rnd;
    }
}
