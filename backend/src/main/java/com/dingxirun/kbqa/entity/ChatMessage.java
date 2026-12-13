package com.dingxirun.kbqa.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("chat_message")
public class ChatMessage {
    @TableId
    private Long messageId;
    private Long sessionId;
    private String role;
    private String content;
    private Integer tokenCount;
    private Integer latencyMs;
    private String refDocIds;
    private LocalDateTime createdAt;
}
