package com.zyh.pay.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("account_flow")
public class AccountFlow {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String flowNo;

    private String bizNo;

    private String accountNo;

    /**
     * D 借 / C 贷
     */
    private String direction;

    private Long amount;

    private Long balanceAfter;

    private LocalDateTime createTime;
}
