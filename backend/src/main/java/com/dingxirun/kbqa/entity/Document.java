package com.dingxirun.kbqa.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("document")
public class Document {
    @TableId
    private Long docId;
    private Long kbId;
    private Long categoryId;
    private Long uploaderId;
    private String title;
    private String content;
    private Integer sourceType;
    private Long fileSize;
    private Integer chunkCount;
    private Integer status;
    private Integer deleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
