package com.zyh.pay.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("pay_order")
public class PayOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String payNo;

    private String bizOrderNo;

    private String appId;

    private Long amount;

    private String channel;

    private String status;

    private String channelTradeNo;

    private LocalDateTime expireTime;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
