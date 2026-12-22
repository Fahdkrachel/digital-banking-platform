package com.krachelfahd.rag.service;

import com.krachelfahd.rag.model.KnowledgeChunk;
import com.krachelfahd.rag.model.SearchResult;
import org.junit.jupiter.api.Test;
import com.krachelfahd.rag.embedding.EmbeddingService;
import com.krachelfahd.rag.store.KnowledgeStore;
import static org.mockito.Mockito.*;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

class HybridSearchServiceTest {
    @Test void exactReferenceComesFirstAndDuplicatesAreRemoved() {
        var reference = new SearchResult(new KnowledgeChunk("base.pdf", 4, "TEXT", "REG-009", null), 1);
        var semantic = new SearchResult(new KnowledgeChunk("base.pdf", 5, "TEXT", "Retrait", null), 0.9);
        var results = HybridSearchService.fuse(List.of(reference), List.of(reference),
            List.of(semantic, reference), 3);
        assertThat(results).containsExactly(reference, semantic);
    }

    @Test void emptyListsProduceNoResults() {
        assertThat(HybridSearchService.fuse(List.of(), List.of(), List.of(), 3)).isEmpty();
    }

    @Test void referenceIsKeptEvenWhenSemanticScoreIsLow() {
        var embeddings = mock(EmbeddingService.class);
        var store = mock(KnowledgeStore.class);
        var reference = new SearchResult(new KnowledgeChunk("base.pdf", 4, "TEXT", "REG-009", null), 1);
        var low = new SearchResult(new KnowledgeChunk("base.pdf", 5, "TEXT", "Autre", null), 0.5);
        when(store.searchReference("REG-009", 5)).thenReturn(List.of(reference));
        when(store.searchWords("REG-009", 10)).thenReturn(List.of());
        when(embeddings.queryVector("REG-009")).thenReturn("vector");
        when(store.search("vector", 10)).thenReturn(List.of(low));
        assertThat(new HybridSearchService(embeddings, store, 0.75, mock(TableSearchService.class)).search("REG-009"))
            .containsExactly(reference);
    }
}