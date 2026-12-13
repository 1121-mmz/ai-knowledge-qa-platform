package com.dingxirun.kbqa.integration.rag;

import java.util.List;

public record RagChatRequest(
        Long sessionId,
        Long kbId,
        String query,
        List<RagHistoryMessage> history
) {
}
