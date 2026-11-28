package com.zyh.pay.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.zyh.pay.channel.mock.MockChannelTrade;
import com.zyh.pay.channel.mock.MockChannelTradeMapper;
import com.zyh.pay.common.BizException;
import com.zyh.pay.entity.PayOrder;
import com.zyh.pay.entity.ReconBatch;
import com.zyh.pay.entity.ReconDiff;
import com.zyh.pay.enums.PayStatus;
import com.zyh.pay.mapper.PayOrderMapper;
import com.zyh.pay.mapper.ReconBatchMapper;
import com.zyh.pay.mapper.ReconDiffMapper;
import com.zyh.pay.service.PaySuccessHandler;
import com.zyh.pay.service.ReconService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class ReconServiceImpl implements ReconService {

    private static final Logger log = LoggerFactory.getLogger(ReconServiceImpl.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter PAY_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private static final String HANDLE_SUPPLEMENT = "SUPPLEMENT";
    private static final String DIFF_CHANNEL_ONLY = "CHANNEL_ONLY";

    private final PayOrderMapper payOrderMapper;
    private final MockChannelTradeMapper channelTradeMapper;
    private final ReconBatchMapper batchMapper;
    private final ReconDiffMapper diffMapper;
    private final PaySuccessHandler paySuccessHandler;

    public ReconServiceImpl(PayOrderMapper payOrderMapper,
                            MockChannelTradeMapper channelTradeMapper,
                            ReconBatchMapper batchMapper,
                            ReconDiffMapper diffMapper,
                            PaySuccessHandler paySuccessHandler) {
        this.payOrderMapper = payOrderMapper;
        this.channelTradeMapper = channelTradeMapper;
        this.batchMapper = batchMapper;
        this.diffMapper = diffMapper;
        this.paySuccessHandler = paySuccessHandler;
    }

    @Override
    @Transactional
    public ReconBatch reconcile(LocalDate billDate, String channel, boolean force) {
        String batchNo = "RC" + billDate.format(DATE_FORMATTER) + "-" + channel;

        ReconBatch exist = batchMapper.selectOne(new LambdaQueryWrapper<ReconBatch>()
                .eq(ReconBatch::getBillDate, billDate)
                .eq(ReconBatch::getChannel, channel));
        if (exist != null && !force) {
            log.info("对账批次已存在，直接返回 batchNo={}", exist.getBatchNo());
            return exist;
        }

        // 重新对账时保留已处理的差异：处理痕迹不能因为重跑而丢失
        Set<String> handledKeys = new HashSet<>();
        if (exist != null) {
            List<ReconDiff> handled = diffMapper.selectList(new LambdaQueryWrapper<ReconDiff>()
                    .eq(ReconDiff::getBatchNo, exist.getBatchNo())
                    .eq(ReconDiff::getStatus, 1));
            handled.forEach(d -> handledKeys.add(diffKey(d.getDiffType(), d.getChannelTradeNo())));
            diffMapper.delete(new LambdaQueryWrapper<ReconDiff>()
                    .eq(ReconDiff::getBatchNo, exist.getBatchNo())
                    .eq(ReconDiff::getStatus, 0));
        }

        List<MockChannelTrade> channelTrades = channelTradeMapper.selectSuccessByDate(billDate);
        List<PayOrder> localOrders = payOrderMapper.selectSuccessByDate(billDate).stream()
                .filter(o -> channel.equals(o.getChannel()))
                .toList();

        Map<String, MockChannelTrade> channelMap = new LinkedHashMap<>();
        for (MockChannelTrade trade : channelTrades) {
            channelMap.put(trade.getChannelTradeNo(), trade);
        }

        List<ReconDiff> diffs = new ArrayList<>();
        int matched = 0;

        for (PayOrder order : localOrders) {
            MockChannelTrade trade = channelMap.remove(order.getChannelTradeNo());
            if (trade == null) {
                diffs.add(buildDiff(batchNo, "LOCAL_ONLY", order.getPayNo(),
                        order.getChannelTradeNo(), order.getAmount(), null));
                continue;
            }
            if (!trade.getAmount().equals(order.getAmount())) {
                diffs.add(buildDiff(batchNo, "AMOUNT_MISMATCH", order.getPayNo(),
                        order.getChannelTradeNo(), order.getAmount(), trade.getAmount()));
            } else {
                matched++;
            }
        }

        // 剩下的就是渠道有、本地没有
        for (MockChannelTrade trade : channelMap.values()) {
            diffs.add(buildDiff(batchNo, "CHANNEL_ONLY", trade.getPayNo(),
                    trade.getChannelTradeNo(), null, trade.getAmount()));
        }

        List<ReconDiff> toInsert = diffs.stream()
                .filter(d -> !handledKeys.contains(diffKey(d.getDiffType(), d.getChannelTradeNo())))
                .toList();

        ReconBatch batch = exist != null ? exist : new ReconBatch();
        batch.setBatchNo(batchNo);
        batch.setBillDate(billDate);
        batch.setChannel(channel);
        batch.setTotalCount(channelTrades.size());
        batch.setTotalAmount(channelTrades.stream().mapToLong(MockChannelTrade::getAmount).sum());
        batch.setMatchedCount(matched);
        batch.setDiffCount(diffs.size());
        batch.setStatus("FINISHED");
        batch.setUpdateTime(LocalDateTime.now());
        if (exist == null) {
            batch.setCreateTime(LocalDateTime.now());
            batchMapper.insert(batch);
        } else {
            batchMapper.updateById(batch);
        }
        toInsert.forEach(diffMapper::insert);

        log.info("对账完成 batchNo={} 渠道 {} 笔 / 本地 {} 笔，匹配 {} 笔，新增差异 {} 笔，沿用已处理 {} 笔",
                batchNo, channelTrades.size(), localOrders.size(), matched, toInsert.size(), handledKeys.size());
        return batch;
    }

    private String diffKey(String diffType, String channelTradeNo) {
        return diffType + "|" + channelTradeNo;
    }

    private ReconDiff buildDiff(String batchNo, String diffType, String payNo,
                                String channelTradeNo, Long localAmount, Long channelAmount) {
        ReconDiff diff = new ReconDiff();
        diff.setBatchNo(batchNo);
        diff.setDiffType(diffType);
        diff.setPayNo(payNo);
        diff.setChannelTradeNo(channelTradeNo);
        diff.setLocalAmount(localAmount);
        diff.setChannelAmount(channelAmount);
        diff.setStatus(0);
        diff.setCreateTime(LocalDateTime.now());
        return diff;
    }

    @Override
    @Transactional
    public void handleDiff(Long diffId, String handleType, String remark) {
        ReconDiff diff = diffMapper.selectById(diffId);
        if (diff == null) {
            throw new BizException(404, "差异记录不存在：" + diffId);
        }
        if (HANDLE_SUPPLEMENT.equals(handleType) && !DIFF_CHANNEL_ONLY.equals(diff.getDiffType())) {
            throw new BizException(4003, "只有「渠道有本地无」的差异才允许补单");
        }

        // 条件更新抢占这条差异：并发下只有一个处理人能成功
        int affected = diffMapper.update(null, new LambdaUpdateWrapper<ReconDiff>()
                .eq(ReconDiff::getId, diffId)
                .eq(ReconDiff::getStatus, 0)
                .set(ReconDiff::getStatus, 1)
                .set(ReconDiff::getHandleType, handleType)
                .set(ReconDiff::getHandleRemark, remark)
                .set(ReconDiff::getHandleTime, LocalDateTime.now()));
        if (affected == 0) {
            throw new BizException(4001, "该差异已被处理，请刷新后查看");
        }

        if (HANDLE_SUPPLEMENT.equals(handleType)) {
            supplement(diff);
        }
        log.info("差异已处理 diffId={} type={} handleType={} remark={}", diffId, diff.getDiffType(), handleType, remark);
    }

    /**
     * 以渠道为准补单：本地新建一条支付单并直接置为成功，同时完成记账。
     */
    private void supplement(ReconDiff diff) {
        ReconBatch batch = batchMapper.selectOne(new LambdaQueryWrapper<ReconBatch>()
                .eq(ReconBatch::getBatchNo, diff.getBatchNo()));
        if (batch == null) {
            throw new BizException(404, "对账批次不存在：" + diff.getBatchNo());
        }

        PayOrder order = new PayOrder();
        order.setPayNo("P" + LocalDateTime.now().format(PAY_NO_FORMATTER)
                + ThreadLocalRandom.current().nextInt(1000, 10000));
        order.setAppId("APP_DEMO");
        order.setBizOrderNo("RECON-" + diff.getChannelTradeNo());
        order.setAmount(diff.getChannelAmount());
        order.setChannel(batch.getChannel());
        order.setChannelTradeNo(diff.getChannelTradeNo());
        order.setStatus(PayStatus.PAYING.name());
        order.setExpireTime(LocalDateTime.now().plusMinutes(30));
        order.setVersion(0);
        order.setCreateTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        payOrderMapper.insert(order);

        paySuccessHandler.markSuccess(order.getPayNo(), diff.getChannelTradeNo(), "RECON_SUPPLEMENT");
        log.info("补单完成 原差异 diffId={} 新支付单 payNo={}", diff.getId(), order.getPayNo());
    }
}
