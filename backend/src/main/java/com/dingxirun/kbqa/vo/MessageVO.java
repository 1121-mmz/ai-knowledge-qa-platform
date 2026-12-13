package com.dingxirun.kbqa.vo;

import java.time.LocalDateTime;

public record MessageVO(
        Long messageId,
        String role,
        String content,
        Integer tokenCount,
        Integer latencyMs,
        String refDocIds,
        LocalDateTime createdAt
) {
}
