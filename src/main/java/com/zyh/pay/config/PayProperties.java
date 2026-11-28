package com.zyh.pay.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "pay")
public class PayProperties {

    /**
     * 支付单有效期（分钟）
     */
    private int orderExpireMinutes = 15;

    /**
     * PAYING 状态超过多少秒才纳入补偿扫描
     */
    private int compensateDelaySeconds = 30;

    /**
     * 每轮补偿最多处理多少单
     */
    private int compensateBatchSize = 50;
}
