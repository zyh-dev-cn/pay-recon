package com.zyh.pay.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("pay_notify_log")
public class PayNotifyLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String notifyId;

    private String payNo;

    private String channel;

    private String rawBody;

    private String sign;

    private Integer processStatus;

    private LocalDateTime createTime;
}
