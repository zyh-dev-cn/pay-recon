package com.zyh.pay.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zyh.pay.common.Result;
import com.zyh.pay.entity.Account;
import com.zyh.pay.entity.AccountFlow;
import com.zyh.pay.mapper.AccountFlowMapper;
import com.zyh.pay.mapper.AccountMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ledger")
public class LedgerController {

    private final AccountMapper accountMapper;
    private final AccountFlowMapper flowMapper;

    public LedgerController(AccountMapper accountMapper, AccountFlowMapper flowMapper) {
        this.accountMapper = accountMapper;
        this.flowMapper = flowMapper;
    }

    @GetMapping("/accounts")
    public Result<List<Account>> accounts() {
        return Result.ok(accountMapper.selectList(null));
    }

    @GetMapping("/flows/{bizNo}")
    public Result<List<AccountFlow>> flows(@PathVariable String bizNo) {
        return Result.ok(flowMapper.selectList(
                new LambdaQueryWrapper<AccountFlow>().eq(AccountFlow::getBizNo, bizNo)));
    }

    /**
     * 试算平衡：全部借方金额之和必须等于全部贷方金额之和。
     */
    @GetMapping("/check")
    public Result<Map<String, Object>> check() {
        long debit = flowMapper.sumByDirection("D");
        long credit = flowMapper.sumByDirection("C");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalDebit", debit);
        data.put("totalCredit", credit);
        data.put("balanced", debit == credit);
        return Result.ok(data);
    }
}
