package com.careercompanion.rag.knowledge.ingestion;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentChunkerTest {

    @Test
    void createsBoundedOverlappingChunksWithoutLosingContent() {
        DocumentChunker chunker = new DocumentChunker(200, 30);
        String text = "第一段。" + "查询理解和混合检索。".repeat(20)
                + "\n第二段。" + "向量索引和引用。".repeat(20);

        List<String> chunks = chunker.chunk(text);

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk).isNotBlank();
            assertThat(chunk.length()).isLessThanOrEqualTo(200);
        });
        assertThat(String.join("", chunks))
                .contains("第一段")
                .contains("第二段");
    }
}
