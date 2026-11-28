package com.zyh.pay.channel;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ChannelTrade {

    private String channelTradeNo;

    private String payNo;

    private Long amount;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime payTime;
}
