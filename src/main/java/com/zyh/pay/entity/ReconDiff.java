package com.zyh.pay.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("recon_diff")
public class ReconDiff {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String batchNo;

    /**
     * LOCAL_ONLY / CHANNEL_ONLY / AMOUNT_MISMATCH / STATUS_MISMATCH
     */
    private String diffType;

    private String payNo;

    private String channelTradeNo;

    private Long localAmount;

    private Long channelAmount;

    private Integer status;

    private String handleType;

    private String handleRemark;

    private LocalDateTime handleTime;

    private LocalDateTime createTime;
}
