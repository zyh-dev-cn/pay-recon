package com.zyh.pay.controller;

import com.zyh.pay.common.Result;
import com.zyh.pay.task.PayCompensateTask;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pay/compensate")
public class CompensateController {

    private final PayCompensateTask payCompensateTask;

    public CompensateController(PayCompensateTask payCompensateTask) {
        this.payCompensateTask = payCompensateTask;
    }

    /**
     * 手动触发一次补偿，便于验证和运维排查。
     */
    @PostMapping("/run")
    public Result<Integer> run() {
        return Result.ok(payCompensateTask.compensate());
    }
}
