package com.zyh.pay.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zyh.pay.entity.LocalMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface LocalMessageMapper extends BaseMapper<LocalMessage> {

    /**
     * 捞出「待发送且已到重试时间」的消息，按 id 顺序保证先入先发。
     */
    @Select("SELECT * FROM local_message WHERE status = 0 AND next_retry_time <= NOW() " +
            "ORDER BY id LIMIT #{limit}")
    List<LocalMessage> selectPending(@Param("limit") int limit);
}
