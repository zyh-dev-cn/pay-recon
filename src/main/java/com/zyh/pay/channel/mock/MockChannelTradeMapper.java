package com.zyh.pay.channel.mock;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface MockChannelTradeMapper extends BaseMapper<MockChannelTrade> {

    /**
     * 模拟「渠道账单」：某天成功交易的明细。
     */
    @Select("SELECT * FROM mock_channel_trade WHERE status = 'SUCCESS' AND DATE(create_time) = #{date}")
    List<MockChannelTrade> selectSuccessByDate(@Param("date") LocalDate date);
}
