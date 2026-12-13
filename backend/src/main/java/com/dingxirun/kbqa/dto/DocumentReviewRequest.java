package com.dingxirun.kbqa.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DocumentReviewRequest {
    @NotNull(message = "审核结论不能为空")
    private Boolean approved;

    @Size(max = 500, message = "审核备注不能超过 500 个字符")
    private String remark;
}
