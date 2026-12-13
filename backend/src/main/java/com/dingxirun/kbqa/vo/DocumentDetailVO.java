package com.dingxirun.kbqa.vo;

import java.time.LocalDateTime;

public record DocumentDetailVO(
        Long docId,
        Long kbId,
        String title,
        String content,
        Integer status,
        String statusName,
        Integer chunkCount,
        Long uploaderId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
