package com.zyh.pay.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.zyh.pay.config.RabbitConfig;
import com.zyh.pay.entity.LocalMessage;
import com.zyh.pay.mapper.LocalMessageMapper;
import com.zyh.pay.service.LocalMessageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class LocalMessageServiceImpl implements LocalMessageService {

    private static final Logger log = LoggerFactory.getLogger(LocalMessageServiceImpl.class);

    private static final int BATCH_SIZE = 20;
    private static final int MAX_RETRY = 10;

    private final LocalMessageMapper messageMapper;
    private final RabbitTemplate rabbitTemplate;

    public LocalMessageServiceImpl(LocalMessageMapper messageMapper, RabbitTemplate rabbitTemplate) {
        this.messageMapper = messageMapper;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    @Transactional
    public void savePending(String bizNo, String payload) {
        LocalMessage message = new LocalMessage();
        message.setMsgNo("M" + UUID.randomUUID().toString().replace("-", ""));
        message.setBizNo(bizNo);
        message.setExchangeName(RabbitConfig.PAY_EXCHANGE);
        message.setRoutingKey(RabbitConfig.PAY_SUCCESS_ROUTING_KEY);
        message.setPayload(payload);
        message.setStatus(0);
        message.setRetryCount(0);
        message.setNextRetryTime(LocalDateTime.now());
        message.setCreateTime(LocalDateTime.now());
        message.setUpdateTime(LocalDateTime.now());
        messageMapper.insert(message);
    }

    @Override
    public int dispatchPending() {
        List<LocalMessage> pending = messageMapper.selectPending(BATCH_SIZE);
        int sent = 0;
        for (LocalMessage message : pending) {
            try {
                rabbitTemplate.convertAndSend(message.getExchangeName(),
                        message.getRoutingKey(), message.getPayload(), m -> {
                            m.getMessageProperties().setMessageId(message.getMsgNo());
                            return m;
                        });
                markSent(message.getId());
                sent++;
            } catch (Exception e) {
                markRetry(message, e);
            }
        }
        return sent;
    }

    private void markSent(Long id) {
        messageMapper.update(null, new LambdaUpdateWrapper<LocalMessage>()
                .eq(LocalMessage::getId, id)
                .eq(LocalMessage::getStatus, 0)
                .set(LocalMessage::getStatus, 1)
                .set(LocalMessage::getUpdateTime, LocalDateTime.now()));
    }

    private void markRetry(LocalMessage message, Exception e) {
        int retry = message.getRetryCount() == null ? 0 : message.getRetryCount();
        int next = retry + 1;
        // 指数退避：5s、10s、20s…上限 300s，避免失败时高频重试打爆 MQ
        long delaySeconds = Math.min(300L, (long) Math.pow(2, retry) * 5);
        messageMapper.update(null, new LambdaUpdateWrapper<LocalMessage>()
                .eq(LocalMessage::getId, message.getId())
                .eq(LocalMessage::getStatus, 0)
                .set(LocalMessage::getRetryCount, next)
                .set(LocalMessage::getStatus, next >= MAX_RETRY ? 2 : 0)
                .set(LocalMessage::getNextRetryTime, LocalDateTime.now().plusSeconds(delaySeconds))
                .set(LocalMessage::getUpdateTime, LocalDateTime.now()));
        log.warn("消息投递失败 msgNo={} 第 {} 次，{} 秒后重试：{}",
                message.getMsgNo(), next, delaySeconds, e.getMessage());
    }
}
