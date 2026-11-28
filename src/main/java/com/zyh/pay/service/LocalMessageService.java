package com.zyh.pay.service;

public interface LocalMessageService {

    /**
     * 在当前事务内写入一条待发送消息，与业务操作保持原子性。
     */
    void savePending(String bizNo, String payload);

    /**
     * 扫描待发送消息并投递，返回本轮成功条数。
     */
    int dispatchPending();
}
