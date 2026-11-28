package com.zyh.pay.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("account")
public class Account {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String accountNo;

    private String accountName;

    /**
     * USER_SETTLE 商户待结算（负债类） / CHANNEL_RECEIVABLE 渠道应收（资产类）
     */
    private String accountType;

    private Long balance;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
