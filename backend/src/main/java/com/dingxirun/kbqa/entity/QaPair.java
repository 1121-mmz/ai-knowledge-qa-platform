package com.dingxirun.kbqa.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("qa_pair")
public class QaPair {
    @TableId
    private Long qaId;
    private Long kbId;
    private String question;
    private String answer;
    private Long docId;
    private Long hitCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
