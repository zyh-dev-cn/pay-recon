package com.zyh.pay.service;

public interface LedgerService {

    /**
     * 为一笔支付成功记录复式分录：借渠道应收、贷商户待结算。
     * 同一笔支付重复调用只会记一次。
     */
    void recordPaySuccess(String payNo, Long amount);
}
