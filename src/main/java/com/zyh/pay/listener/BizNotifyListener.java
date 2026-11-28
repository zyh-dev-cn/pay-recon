package com.zyh.pay.listener;

import com.zyh.pay.config.RabbitConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 模拟业务方：收到「支付成功」消息后做自己的事（发货、开通会员…）。
 * 这里用 Redis 做消费幂等，避免 MQ 重投导致业务重复执行。
 */
@Component
public class BizNotifyListener {

    private static final Logger log = LoggerFactory.getLogger(BizNotifyListener.class);

    private final StringRedisTemplate redis;

    public BizNotifyListener(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @RabbitListener(queues = RabbitConfig.BIZ_NOTIFY_QUEUE)
    public void onPaySuccess(String payload, Message message) {
        String msgId = message.getMessageProperties().getMessageId();
        Boolean first = redis.opsForValue()
                .setIfAbsent("pay:consumed:" + msgId, "1", Duration.ofHours(24));
        if (Boolean.FALSE.equals(first)) {
            log.info("[业务方] 重复消息，忽略 msgId={}", msgId);
            return;
        }
        log.info("[业务方] 收到支付成功通知 msgId={} payload={}", msgId, payload);
    }
}
