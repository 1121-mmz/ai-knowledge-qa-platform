package com.dingxirun.kbqa.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DocumentVO {
    private Long docId;
    private Long kbId;
    private Long categoryId;
    private Long uploaderId;
    private String title;
    private String kbName;
    private String categoryName;
    private String uploaderName;
    private String tagNames;
    private Integer sourceType;
    private Long fileSize;
    private Integer chunkCount;
    private Integer status;
    private String statusName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
