package com.zyh.pay.service;

import com.zyh.pay.entity.ReconBatch;

import java.time.LocalDate;

public interface ReconService {

    /**
     * 执行某天、某渠道的对账。
     *
     * @param force true 表示已存在批次时删除重建（用于重新对账）
     */
    ReconBatch reconcile(LocalDate billDate, String channel, boolean force);

    /**
     * 处理一条对账差异。处理动作与留痕在同一事务内。
     */
    void handleDiff(Long diffId, String handleType, String remark);
}
