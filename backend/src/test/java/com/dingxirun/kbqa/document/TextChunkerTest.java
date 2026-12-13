package com.dingxirun.kbqa.document;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextChunkerTest {

    private final TextChunker chunker = new TextChunker();

    @Test
    void blankInputProducesNoChunks() {
        assertTrue(chunker.split("   \n\r\n").isEmpty());
    }

    @Test
    void shortTextProducesOneChunk() {
        List<ChunkDraft> chunks = chunker.split("知识库问答平台介绍");
        assertEquals(1, chunks.size());
        assertEquals(0, chunks.getFirst().index());
    }

    @Test
    void longTextProducesOverlappingOrderedChunks() {
        String text = "RAG问答系统".repeat(300);
        List<ChunkDraft> chunks = chunker.split(text);
        assertTrue(chunks.size() > 1);
        for (int i = 0; i < chunks.size(); i++) {
            assertEquals(i, chunks.get(i).index());
            assertFalse(chunks.get(i).content().isBlank());
            assertTrue(chunks.get(i).content().length() <= 800);
        }
    }
}
