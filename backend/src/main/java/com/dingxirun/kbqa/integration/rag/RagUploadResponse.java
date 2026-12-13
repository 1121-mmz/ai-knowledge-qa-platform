package com.dingxirun.kbqa.integration.rag;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RagUploadResponse(
        Integer code,
        String msg,
        @JsonProperty("chunk_count") Integer chunkCount
) {
}
