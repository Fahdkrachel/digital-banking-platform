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

    @Test void combinesExactReferenceTableWordsAndSemanticPrioritizingRelevantSources() {
        var embeddings = mock(EmbeddingService.class);
        var store = mock(KnowledgeStore.class);
        var tables = mock(TableSearchService.class);

        var refHit = new SearchResult(new KnowledgeChunk("Knowledge_Base.pdf", 12, "TEXT", "REG-009 anti-doublon", null), 1.0);
        var tableHit = new SearchResult(new KnowledgeChunk("Knowledge_Base.pdf", 5, "TABLE_ROW",
            "Plafonds et limites. Courant Essentiel — Retrait DAB / jour : 3 000 MAD.", null), 1.0);
        var wordHit = new SearchResult(new KnowledgeChunk("Knowledge_Base.pdf", 5, "TEXT", "Plafonds journaliers", null), 0.6);
        var lowSemantic = new SearchResult(new KnowledgeChunk("Knowledge_Base.pdf", 2, "TEXT", "Intro", null), 0.4);
        var highSemantic = new SearchResult(new KnowledgeChunk("Knowledge_Base.pdf", 23, "TEXT", "FAQ retrait", null), 0.88);

        when(store.searchReference("REG-009", 5)).thenReturn(List.of(refHit));
        when(store.searchWords("REG-009 REG-009 plafond retrait", 10)).thenReturn(List.of(wordHit));
        when(embeddings.queryVector("REG-009 REG-009 plafond retrait")).thenReturn("vec");
        when(store.search("vec", 10)).thenReturn(List.of(highSemantic, lowSemantic));
        when(tables.search("REG-009 REG-009 plafond retrait")).thenReturn(List.of(tableHit));

        var results = new HybridSearchService(embeddings, store, 0.75, tables)
            .search("REG-009 REG-009 plafond retrait");

        verify(store, times(1)).searchReference("REG-009", 5);
        assertThat(results).hasSize(3);
        assertThat(results.get(0)).isEqualTo(refHit);
        assertThat(results.get(1)).isEqualTo(tableHit);
        assertThat(results).doesNotContain(lowSemantic);
    }
}