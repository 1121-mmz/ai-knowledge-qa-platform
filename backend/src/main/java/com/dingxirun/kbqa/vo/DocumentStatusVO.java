package com.dingxirun.kbqa.vo;

public record DocumentStatusVO(
        Long docId,
        Integer status,
        String statusName,
        Integer chunkCount
) {
}
