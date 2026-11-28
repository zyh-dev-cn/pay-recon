package com.zyh.pay.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreatePayOrderRequest {

    @NotBlank(message = "不能为空")
    private String appId;

    @NotBlank(message = "不能为空")
    private String bizOrderNo;

    @NotNull(message = "不能为空")
    @Min(value = 1, message = "必须大于 0（单位：分）")
    private Long amount;

    @NotBlank(message = "不能为空")
    private String channel;
}
