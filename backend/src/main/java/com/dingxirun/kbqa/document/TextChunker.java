package com.dingxirun.kbqa.document;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class TextChunker {

    private static final int CHUNK_SIZE = 800;
    private static final int OVERLAP = 100;

    public List<ChunkDraft> split(String text) {
        String normalized = text == null ? "" : text.replace("\r\n", "\n").replace('\r', '\n').trim();
        if (normalized.isBlank()) {
            return List.of();
        }
        List<ChunkDraft> chunks = new ArrayList<>();
        int start = 0;
        int index = 0;
        while (start < normalized.length()) {
            int end = Math.min(start + CHUNK_SIZE, normalized.length());
            if (end < normalized.length()) {
                int paragraphBreak = normalized.lastIndexOf('\n', end);
                if (paragraphBreak > start + CHUNK_SIZE / 2) {
                    end = paragraphBreak;
                }
            }
            String content = normalized.substring(start, end).trim();
            if (!content.isBlank()) {
                chunks.add(new ChunkDraft(index++, content, estimateTokens(content)));
            }
            if (end >= normalized.length()) {
                break;
            }
            start = Math.max(end - OVERLAP, start + 1);
        }
        return chunks;
    }

    private int estimateTokens(String content) {
        return Math.max(1, content.length() / 2);
    }
}
