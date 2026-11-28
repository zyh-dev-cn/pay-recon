package com.zyh.pay.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class HandleDiffRequest {

    /**
     * SUPPLEMENT / WRITE_OFF / IGNORE
     */
    @NotBlank(message = "handleType 不能为空")
    private String handleType;

    @NotBlank(message = "remark 不能为空，处理差异必须留痕")
    private String remark;
}
