package com.zyh.pay.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zyh.pay.entity.AccountFlow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AccountFlowMapper extends BaseMapper<AccountFlow> {

    @Select("SELECT COALESCE(SUM(amount), 0) FROM account_flow WHERE direction = #{direction}")
    long sumByDirection(@Param("direction") String direction);

    @Select("SELECT COALESCE(SUM(amount), 0) FROM account_flow WHERE biz_no = #{bizNo} AND direction = #{direction}")
    long sumByBizAndDirection(@Param("bizNo") String bizNo, @Param("direction") String direction);
}
