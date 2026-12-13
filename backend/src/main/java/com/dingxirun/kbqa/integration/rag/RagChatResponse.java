package com.dingxirun.kbqa.integration.rag;

import java.util.List;

public record RagChatResponse(
        String answer,
        boolean grounded,
        List<RagCitation> citations,
        int latencyMs
) {
    public static RagChatResponse refusal(int latencyMs) {
        return new RagChatResponse(
                "知识库中暂未找到可支撑回答的内容，建议转人工处理。",
                false,
                List.of(),
                latencyMs
        );
    }
}
