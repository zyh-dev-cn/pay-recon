package com.zyh.pay.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("recon_batch")
public class ReconBatch {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String batchNo;

    private LocalDate billDate;

    private String channel;

    private Integer totalCount;

    private Long totalAmount;

    private Integer matchedCount;

    private Integer diffCount;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
