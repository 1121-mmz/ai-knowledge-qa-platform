package com.dingxirun.kbqa.vo;

import java.time.LocalDateTime;

public record SessionVO(
        Long sessionId,
        Long kbId,
        String title,
        Integer status,
        LocalDateTime lastActive,
        LocalDateTime createdAt
) {
}
