package com.zyh.pay.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zyh.pay.entity.PayOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface PayOrderMapper extends BaseMapper<PayOrder> {

    /**
     * 带前置状态的条件更新：只有当前状态仍等于 from 时才更新。
     * 返回 0 说明状态已被其他线程改掉，本次迁移失败。
     */
    @Update("UPDATE pay_order SET status = #{to}, version = version + 1, update_time = NOW() " +
            "WHERE pay_no = #{payNo} AND status = #{from}")
    int updateStatus(@Param("payNo") String payNo,
                     @Param("from") String from,
                     @Param("to") String to);

    /**
     * 状态迁移的同时写入渠道交易号（发起支付、支付成功两个场景使用）。
     */
    @Update("UPDATE pay_order SET status = #{to}, channel_trade_no = #{channelTradeNo}, " +
            "version = version + 1, update_time = NOW() " +
            "WHERE pay_no = #{payNo} AND status = #{from}")
    int updateStatusWithTradeNo(@Param("payNo") String payNo,
                                @Param("from") String from,
                                @Param("to") String to,
                                @Param("channelTradeNo") String channelTradeNo);

    /**
     * 捞出长时间停留在 PAYING 的单，供补偿任务主动查单。
     */
    @Select("SELECT * FROM pay_order WHERE status = 'PAYING' AND update_time < #{before} " +
            "ORDER BY update_time LIMIT #{limit}")
    List<PayOrder> selectStalePaying(@Param("before") LocalDateTime before, @Param("limit") int limit);

    /**
     * 关单：只有仍处于 PAYING 才能关闭，避免把已成功的单误关。
     */
    @Update("UPDATE pay_order SET status = 'CLOSED', version = version + 1, update_time = NOW() " +
            "WHERE pay_no = #{payNo} AND status = 'PAYING'")
    int closePaying(@Param("payNo") String payNo);

    /**
     * 取某天的本地成功流水，供对账使用。
     */
    @Select("SELECT * FROM pay_order WHERE status = 'SUCCESS' AND DATE(create_time) = #{date}")
    List<PayOrder> selectSuccessByDate(@Param("date") LocalDate date);
}
