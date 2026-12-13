package com.dingxirun.kbqa.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("document_chunk")
public class DocumentChunk {
    @TableId
    private Long chunkId;
    private Long docId;
    private Long kbId;
    private Integer chunkIndex;
    private String content;
    private Integer tokenCount;
    private String vectorId;
    private LocalDateTime createdAt;
}
