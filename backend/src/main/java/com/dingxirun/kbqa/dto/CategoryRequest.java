package com.dingxirun.kbqa.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategoryRequest {
    @NotNull(message = "知识库 ID 不能为空")
    private Long kbId;

    private Long parentId;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 128, message = "分类名称不能超过 128 个字符")
    private String categoryName;

    @Min(value = 0, message = "排序号不能小于 0")
    private Integer sortOrder = 0;
}
