package com.zyh.pay.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zyh.pay.common.BizException;
import com.zyh.pay.entity.Account;
import com.zyh.pay.entity.AccountFlow;
import com.zyh.pay.mapper.AccountFlowMapper;
import com.zyh.pay.mapper.AccountMapper;
import com.zyh.pay.service.LedgerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class LedgerServiceImpl implements LedgerService {

    private static final Logger log = LoggerFactory.getLogger(LedgerServiceImpl.class);

    private static final String ACC_CHANNEL_RECEIVABLE = "ACC_CHANNEL_RECEIVABLE";
    private static final String ACC_USER_SETTLE = "ACC_USER_SETTLE";
    private static final String DEBIT = "D";
    private static final String CREDIT = "C";
    private static final String TYPE_ASSET = "CHANNEL_RECEIVABLE";

    private final AccountMapper accountMapper;
    private final AccountFlowMapper flowMapper;

    public LedgerServiceImpl(AccountMapper accountMapper, AccountFlowMapper flowMapper) {
        this.accountMapper = accountMapper;
        this.flowMapper = flowMapper;
    }

    @Override
    @Transactional
    public void recordPaySuccess(String payNo, Long amount) {
        Long existing = flowMapper.selectCount(
                new LambdaQueryWrapper<AccountFlow>().eq(AccountFlow::getBizNo, payNo));
        if (existing != null && existing > 0) {
            log.info("该笔支付已记账，跳过 payNo={}", payNo);
            return;
        }

        applyEntry(payNo, ACC_CHANNEL_RECEIVABLE, DEBIT, amount);
        applyEntry(payNo, ACC_USER_SETTLE, CREDIT, amount);

        long debit = flowMapper.sumByBizAndDirection(payNo, DEBIT);
        long credit = flowMapper.sumByBizAndDirection(payNo, CREDIT);
        if (debit != credit) {
            throw new BizException(5001, "借贷不平衡 bizNo=" + payNo + "，借 " + debit + " 贷 " + credit);
        }
        log.info("记账完成 payNo={} amount={}", payNo, amount);
    }

    private void applyEntry(String bizNo, String accountNo, String direction, long amount) {
        Account account = accountMapper.selectOne(
                new LambdaQueryWrapper<Account>().eq(Account::getAccountNo, accountNo));
        if (account == null) {
            throw new BizException(5002, "账户不存在：" + accountNo);
        }

        // 资产类账户：借增贷减；负债类账户：贷增借减
        boolean debitNormal = TYPE_ASSET.equals(account.getAccountType());
        boolean isDebit = DEBIT.equals(direction);
        long delta = (debitNormal == isDebit) ? amount : -amount;

        if (accountMapper.addBalance(accountNo, delta) == 0) {
            throw new BizException(5002, "账户不存在：" + accountNo);
        }

        Account latest = accountMapper.selectOne(
                new LambdaQueryWrapper<Account>().eq(Account::getAccountNo, accountNo));

        AccountFlow flow = new AccountFlow();
        flow.setFlowNo("F" + bizNo + direction);
        flow.setBizNo(bizNo);
        flow.setAccountNo(accountNo);
        flow.setDirection(direction);
        flow.setAmount(amount);
        flow.setBalanceAfter(latest.getBalance());
        flow.setCreateTime(LocalDateTime.now());
        flowMapper.insert(flow);
    }
}
