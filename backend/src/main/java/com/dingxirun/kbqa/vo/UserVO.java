package com.dingxirun.kbqa.vo;

import java.time.LocalDateTime;
import java.util.List;

public record UserVO(
        Long userId,
        String username,
        String realName,
        String email,
        String phone,
        Integer status,
        List<String> roles,
        LocalDateTime createdAt
) {
}
