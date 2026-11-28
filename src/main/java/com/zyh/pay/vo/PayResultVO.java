package com.zyh.pay.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class PayResultVO {

    private String payNo;

    private String channelTradeNo;

    private String payUrl;

    private String status;
}
