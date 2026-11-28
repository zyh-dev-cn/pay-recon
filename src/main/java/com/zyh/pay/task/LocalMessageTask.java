package com.zyh.pay.task;

import com.zyh.pay.service.LocalMessageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

@Component
public class LocalMessageTask {

    private static final Logger log = LoggerFactory.getLogger(LocalMessageTask.class);
    private static final String LOCK_KEY = "pay:lock:local-message-dispatch";

    private final LocalMessageService localMessageService;
    private final StringRedisTemplate redis;

    public LocalMessageTask(LocalMessageService localMessageService, StringRedisTemplate redis) {
        this.localMessageService = localMessageService;
        this.redis = redis;
    }

    @Scheduled(fixedDelay = 5000)
    public void dispatch() {
        String token = UUID.randomUUID().toString();
        Boolean locked = redis.opsForValue().setIfAbsent(LOCK_KEY, token, Duration.ofSeconds(20));
        if (!Boolean.TRUE.equals(locked)) {
            return;
        }
        try {
            int sent = localMessageService.dispatchPending();
            if (sent > 0) {
                log.info("本地消息投递成功 {} 条", sent);
            }
        } finally {
            if (token.equals(redis.opsForValue().get(LOCK_KEY))) {
                redis.delete(LOCK_KEY);
            }
        }
    }
}
