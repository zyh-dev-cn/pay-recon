package com.zyh.pay.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zyh.pay.common.Result;
import com.zyh.pay.dto.HandleDiffRequest;
import com.zyh.pay.entity.ReconBatch;
import com.zyh.pay.entity.ReconDiff;
import com.zyh.pay.mapper.ReconBatchMapper;
import com.zyh.pay.mapper.ReconDiffMapper;
import com.zyh.pay.service.ReconService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/recon")
public class ReconController {

    private final ReconService reconService;
    private final ReconBatchMapper batchMapper;
    private final ReconDiffMapper diffMapper;

    public ReconController(ReconService reconService,
                           ReconBatchMapper batchMapper,
                           ReconDiffMapper diffMapper) {
        this.reconService = reconService;
        this.batchMapper = batchMapper;
        this.diffMapper = diffMapper;
    }

    @PostMapping("/run")
    public Result<ReconBatch> run(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "MOCK_ALIPAY") String channel,
            @RequestParam(defaultValue = "false") boolean force) {
        LocalDate billDate = date == null ? LocalDate.now() : date;
        return Result.ok(reconService.reconcile(billDate, channel, force));
    }

    @GetMapping("/batches")
    public Result<List<ReconBatch>> batches() {
        return Result.ok(batchMapper.selectList(
                new LambdaQueryWrapper<ReconBatch>().orderByDesc(ReconBatch::getId)));
    }

    @GetMapping("/diffs")
    public Result<List<ReconDiff>> diffs(@RequestParam String batchNo) {
        return Result.ok(diffMapper.selectList(
                new LambdaQueryWrapper<ReconDiff>().eq(ReconDiff::getBatchNo, batchNo)));
    }

    @PostMapping("/diffs/{id}/handle")
    public Result<Void> handle(@PathVariable Long id, @Valid @RequestBody HandleDiffRequest request) {
        reconService.handleDiff(id, request.getHandleType(), request.getRemark());
        return Result.ok(null);
    }
}
