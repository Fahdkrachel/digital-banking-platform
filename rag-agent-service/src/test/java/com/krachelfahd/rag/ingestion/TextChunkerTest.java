package com.krachelfahd.rag.ingestion;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class TextChunkerTest {
    private final TextChunker chunker = new TextChunker();

    @Test void emptyTextProducesNoChunks() {
        assertThat(chunker.split(null)).isEmpty();
        assertThat(chunker.split("  ")).isEmpty();
    }

    @Test void shortTextIsPreserved() {
        assertThat(chunker.split("Règle REG-009")).containsExactly("Règle REG-009");
    }

    @Test void longTextProducesBoundedOverlappingChunks() {
        var chunks = chunker.split("plafond retrait ".repeat(150));
        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk -> assertThat(chunk.length()).isLessThanOrEqualTo(1000));
    }
}
