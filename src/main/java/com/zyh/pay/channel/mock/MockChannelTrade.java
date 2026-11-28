package com.zyh.pay.channel.mock;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("mock_channel_trade")
public class MockChannelTrade {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String channelTradeNo;

    private String payNo;

    private Long amount;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime payTime;
}
