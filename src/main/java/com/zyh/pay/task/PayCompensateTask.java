package com.zyh.pay.task;

import com.zyh.pay.channel.ChannelTrade;
import com.zyh.pay.channel.PayChannelClient;
import com.zyh.pay.config.PayProperties;
import com.zyh.pay.entity.PayOrder;
import com.zyh.pay.mapper.PayOrderMapper;
import com.zyh.pay.service.PaySuccessHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 支付结果补偿：定时扫描长时间停留在 PAYING 的订单，主动向渠道查单。
 * 用于兜住「用户已付款但回调丢失」的漏单场景。
 */
@Component
public class PayCompensateTask {

    private static final Logger log = LoggerFactory.getLogger(PayCompensateTask.class);
    private static final String LOCK_KEY = "pay:compensate:lock";
    private static final long LOCK_TTL_SECONDS = 25;

    private final PayOrderMapper payOrderMapper;
    private final PayChannelClient payChannelClient;
    private final PaySuccessHandler paySuccessHandler;
    private final PayProperties properties;
    private final StringRedisTemplate redis;

    public PayCompensateTask(PayOrderMapper payOrderMapper,
                             PayChannelClient payChannelClient,
                             PaySuccessHandler paySuccessHandler,
                             PayProperties properties,
                             StringRedisTemplate redis) {
        this.payOrderMapper = payOrderMapper;
        this.payChannelClient = payChannelClient;
        this.paySuccessHandler = paySuccessHandler;
        this.properties = properties;
        this.redis = redis;
    }

    @Scheduled(fixedDelayString = "${pay.compensate-interval-ms:30000}", initialDelay = 20000)
    public void scheduledCompensate() {
        compensate();
    }

    /**
     * @return 本轮修正的订单数
     */
    public int compensate() {
        String token = UUID.randomUUID().toString();
        Boolean locked = redis.opsForValue()
                .setIfAbsent(LOCK_KEY, token, Duration.ofSeconds(LOCK_TTL_SECONDS));
        if (!Boolean.TRUE.equals(locked)) {
            log.debug("补偿任务已被其他实例持有，跳过本轮");
            return 0;
        }
        try {
            return doCompensate();
        } finally {
            // 只释放自己的锁，避免误删其他实例持有的锁
            if (token.equals(redis.opsForValue().get(LOCK_KEY))) {
                redis.delete(LOCK_KEY);
            }
        }
    }

    private int doCompensate() {
        LocalDateTime before = LocalDateTime.now().minusSeconds(properties.getCompensateDelaySeconds());
        List<PayOrder> orders = payOrderMapper.selectStalePaying(before, properties.getCompensateBatchSize());
        int fixed = 0;

        for (PayOrder order : orders) {
            try {
                ChannelTrade trade = payChannelClient.queryTrade(order.getChannelTradeNo());
                if (trade == null) {
                    continue;
                }
                if ("SUCCESS".equals(trade.getStatus())) {
                    paySuccessHandler.markSuccess(order.getPayNo(), trade.getChannelTradeNo(), "补偿查单");
                    fixed++;
                } else if (order.getExpireTime() != null
                        && order.getExpireTime().isBefore(LocalDateTime.now())) {
                    if (payOrderMapper.closePaying(order.getPayNo()) > 0) {
                        log.info("超时未支付，已关单 payNo={}", order.getPayNo());
                    }
                }
            } catch (Exception e) {
                log.warn("补偿处理失败 payNo={}", order.getPayNo(), e);
            }
        }

        if (!orders.isEmpty()) {
            log.info("补偿扫描 {} 单，修正 {} 单", orders.size(), fixed);
        }
        return fixed;
    }
}
