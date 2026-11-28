package com.zyh.pay.dto;

import lombok.Data;

@Data
public class PayNotifyRequest {

    private String notifyId;

    private String payNo;

    private String channelTradeNo;

    private Long amount;

    private String status;

    private Long timestamp;

    private String nonce;

    private String sign;
}
