package com.dingxirun.kbqa.vo;

import java.util.List;

public record AuthVO(
        Long userId,
        String username,
        String realName,
        List<String> roles,
        String token,
        long expiresInSeconds
) {
}
