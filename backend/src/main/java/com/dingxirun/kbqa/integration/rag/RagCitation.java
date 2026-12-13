package com.dingxirun.kbqa.integration.rag;

public record RagCitation(
        Long docId,
        String source,
        String title,
        String snippet
) {
}
