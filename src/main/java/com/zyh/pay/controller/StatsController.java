package com.zyh.pay.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zyh.pay.common.Result;
import com.zyh.pay.entity.LocalMessage;
import com.zyh.pay.entity.PayOrder;
import com.zyh.pay.entity.ReconDiff;
import com.zyh.pay.mapper.LocalMessageMapper;
import com.zyh.pay.mapper.PayOrderMapper;
import com.zyh.pay.mapper.ReconDiffMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final PayOrderMapper payOrderMapper;
    private final ReconDiffMapper diffMapper;
    private final LocalMessageMapper messageMapper;

    public StatsController(PayOrderMapper payOrderMapper,
                           ReconDiffMapper diffMapper,
                           LocalMessageMapper messageMapper) {
        this.payOrderMapper = payOrderMapper;
        this.diffMapper = diffMapper;
        this.messageMapper = messageMapper;
    }

    @GetMapping
    public Result<Map<String, Object>> overview() {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        List<PayOrder> todaySuccess = payOrderMapper.selectList(new LambdaQueryWrapper<PayOrder>()
                .eq(PayOrder::getStatus, "SUCCESS")
                .ge(PayOrder::getCreateTime, startOfDay));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("todaySuccessCount", todaySuccess.size());
        data.put("todaySuccessAmount", todaySuccess.stream().mapToLong(PayOrder::getAmount).sum());
        data.put("totalOrderCount", payOrderMapper.selectCount(null));
        data.put("pendingDiffCount", diffMapper.selectCount(
                new LambdaQueryWrapper<ReconDiff>().eq(ReconDiff::getStatus, 0)));
        data.put("pendingMessageCount", messageMapper.selectCount(
                new LambdaQueryWrapper<LocalMessage>().eq(LocalMessage::getStatus, 0)));
        return Result.ok(data);
    }
}
