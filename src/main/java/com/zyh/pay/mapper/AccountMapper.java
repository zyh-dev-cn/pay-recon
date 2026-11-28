package com.zyh.pay.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zyh.pay.entity.Account;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface AccountMapper extends BaseMapper<Account> {

    /**
     * 原子调整余额：交给数据库做加法，避免「读-改-写」并发丢更新。
     */
    @Update("UPDATE account SET balance = balance + #{delta}, version = version + 1, update_time = NOW() " +
            "WHERE account_no = #{accountNo}")
    int addBalance(@Param("accountNo") String accountNo, @Param("delta") long delta);
}
