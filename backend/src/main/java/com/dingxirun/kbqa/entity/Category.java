package com.dingxirun.kbqa.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("category")
public class Category {
    @TableId(type = IdType.AUTO)
    private Long categoryId;
    private Long kbId;
    private Long parentId;
    private String categoryName;
    private Integer sortOrder;
    private LocalDateTime createdAt;
}
