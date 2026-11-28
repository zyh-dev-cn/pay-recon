package com.zyh.pay.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zyh.pay.common.Result;
import com.zyh.pay.entity.LocalMessage;
import com.zyh.pay.mapper.LocalMessageMapper;
import com.zyh.pay.service.LocalMessageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final LocalMessageMapper messageMapper;
    private final LocalMessageService localMessageService;

    public MessageController(LocalMessageMapper messageMapper, LocalMessageService localMessageService) {
        this.messageMapper = messageMapper;
        this.localMessageService = localMessageService;
    }

    @GetMapping
    public Result<List<LocalMessage>> list() {
        return Result.ok(messageMapper.selectList(
                new LambdaQueryWrapper<LocalMessage>().orderByDesc(LocalMessage::getId).last("LIMIT 20")));
    }

    /**
     * 手动触发一轮投递，方便演示（定时任务每 5 秒自动跑一次）。
     */
    @PostMapping("/dispatch")
    public Result<Integer> dispatch() {
        return Result.ok(localMessageService.dispatchPending());
    }
}
