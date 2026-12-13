package com.dingxirun.kbqa.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FeedbackRequest {
    @NotNull(message = "消息 ID 不能为空")
    private Long messageId;

    @NotNull(message = "评分不能为空")
    @Min(value = 1, message = "评分范围是 1-5")
    @Max(value = 5, message = "评分范围是 1-5")
    private Integer rating;

    @Size(max = 1024, message = "反馈内容不能超过 1024 个字符")
    private String comment;
}
