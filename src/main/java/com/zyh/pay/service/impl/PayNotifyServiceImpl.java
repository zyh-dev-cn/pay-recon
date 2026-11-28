package com.zyh.pay.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zyh.pay.channel.ChannelSignUtil;
import com.zyh.pay.channel.mock.MockChannelConstants;
import com.zyh.pay.common.BizException;
import com.zyh.pay.dto.PayNotifyRequest;
import com.zyh.pay.entity.PayNotifyLog;
import com.zyh.pay.entity.PayOrder;
import com.zyh.pay.mapper.PayNotifyLogMapper;
import com.zyh.pay.mapper.PayOrderMapper;
import com.zyh.pay.service.PayNotifyService;
import com.zyh.pay.service.PaySuccessHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class PayNotifyServiceImpl implements PayNotifyService {

    private static final Logger log = LoggerFactory.getLogger(PayNotifyServiceImpl.class);
    private static final long MAX_SKEW_SECONDS = 300;

    private final PayOrderMapper payOrderMapper;
    private final PayNotifyLogMapper notifyLogMapper;
    private final PaySuccessHandler paySuccessHandler;
    private final StringRedisTemplate redis;

    public PayNotifyServiceImpl(PayOrderMapper payOrderMapper,
                                PayNotifyLogMapper notifyLogMapper,
                                PaySuccessHandler paySuccessHandler,
                                StringRedisTemplate redis) {
        this.payOrderMapper = payOrderMapper;
        this.notifyLogMapper = notifyLogMapper;
        this.paySuccessHandler = paySuccessHandler;
        this.redis = redis;
    }

    @Override
    public void handle(PayNotifyRequest request, String rawBody) {
        // 1. 验签：证明报文确实来自渠道，且内容没被改过
        String content = ChannelSignUtil.buildContent(request.getPayNo(), request.getChannelTradeNo(),
                request.getAmount(), request.getStatus(), request.getTimestamp(), request.getNonce());
        if (!ChannelSignUtil.verify(MockChannelConstants.SECRET, content, request.getSign())) {
            throw new BizException(4010, "签名校验失败");
        }

        // 2. 时间戳窗口：超过 5 分钟的回调一律拒绝，防止旧报文被重放
        long now = System.currentTimeMillis() / 1000;
        if (request.getTimestamp() == null || Math.abs(now - request.getTimestamp()) > MAX_SKEW_SECONDS) {
            throw new BizException(4020, "回调时间戳超出允许范围");
        }

        // 3. nonce 防重放：同一个 nonce 在 5 分钟内只能出现一次
        Boolean first = redis.opsForValue()
                .setIfAbsent("pay:notify:nonce:" + request.getNonce(), "1", Duration.ofMinutes(5));
        if (Boolean.FALSE.equals(first)) {
            log.info("重复回调（nonce 已存在），忽略 notifyId={}", request.getNotifyId());
            return;
        }

        // 4. 落回调流水（幂等表）：notifyId 重复说明这条通知处理过
        PayNotifyLog notifyLog = new PayNotifyLog();
        notifyLog.setNotifyId(request.getNotifyId());
        notifyLog.setPayNo(request.getPayNo());
        notifyLog.setChannel(MockChannelConstants.CHANNEL_CODE);
        notifyLog.setRawBody(rawBody);
        notifyLog.setSign(request.getSign());
        notifyLog.setProcessStatus(0);
        notifyLog.setCreateTime(LocalDateTime.now());
        try {
            notifyLogMapper.insert(notifyLog);
        } catch (DuplicateKeyException e) {
            log.warn("回调流水已存在（notifyId 重复），忽略 notifyId={}", request.getNotifyId());
            return;
        }

        try {
            process(request);
            notifyLog.setProcessStatus(1);
            notifyLogMapper.updateById(notifyLog);
        } catch (RuntimeException e) {
            notifyLog.setProcessStatus(3);
            notifyLogMapper.updateById(notifyLog);
            throw e;
        }
    }

    private void process(PayNotifyRequest request) {
        PayOrder order = payOrderMapper.selectOne(
                new LambdaQueryWrapper<PayOrder>().eq(PayOrder::getPayNo, request.getPayNo()));
        if (order == null) {
            throw new BizException(404, "支付单不存在：" + request.getPayNo());
        }

        // 金额以本地为准，渠道传来的金额只用来比对，不直接采用
        if (!order.getAmount().equals(request.getAmount())) {
            throw new BizException(4030, "回调金额与支付单不一致：本地 " + order.getAmount()
                    + "，渠道 " + request.getAmount());
        }

        if (!"SUCCESS".equals(request.getStatus())) {
            throw new BizException(4031, "暂不支持的渠道状态：" + request.getStatus());
        }

        paySuccessHandler.markSuccess(request.getPayNo(), request.getChannelTradeNo(), "回调");
    }
}
