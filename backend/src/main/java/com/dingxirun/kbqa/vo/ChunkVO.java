package com.dingxirun.kbqa.vo;

public record ChunkVO(
        Long chunkId,
        Integer chunkIndex,
        String content,
        Integer tokenCount,
        String vectorId
) {
}
