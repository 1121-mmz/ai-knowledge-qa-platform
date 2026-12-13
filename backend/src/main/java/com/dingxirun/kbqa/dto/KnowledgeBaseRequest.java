package com.dingxirun.kbqa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class KnowledgeBaseRequest {
    @NotBlank(message = "知识库名称不能为空")
    @Size(max = 128, message = "知识库名称不能超过 128 个字符")
    private String kbName;

    @Size(max = 512, message = "知识库说明不能超过 512 个字符")
    private String description;
}
