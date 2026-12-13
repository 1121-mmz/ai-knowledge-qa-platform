package com.dingxirun.kbqa.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("document_tag")
public class DocumentTag {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long docId;
    private Long tagId;
    private LocalDateTime createdAt;
}
