package com.krachelfahd.rag.service;

import com.krachelfahd.rag.llm.LlmClient;
import com.krachelfahd.rag.model.KnowledgeChunk;
import com.krachelfahd.rag.model.SearchResult;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class RagServiceTest {
    private final HybridSearchService search = mock(HybridSearchService.class);
    private final LlmClient llm = mock(LlmClient.class);
    private final RagService rag = new RagService(search, llm);

    @Test void noRelevantSourceDoesNotCallModel() {
        when(search.search("Question")).thenReturn(List.of());
        assertThat(rag.ask("Question").answer()).isEqualTo("Je ne trouve pas l'information.");
        verifyNoInteractions(llm);
    }

    @Test void returnsSourceWithAnswer() {
        var hit = new SearchResult(new KnowledgeChunk("Knowledge_Base.pdf", 12, "TEXT", "REG-009", null), 0.9);
        when(search.search("Question")).thenReturn(List.of(hit));
        when(llm.enabled()).thenReturn(true);
        when(llm.answer(anyString())).thenReturn("Réponse [page 12]");
        var answer = rag.ask("Question");
        assertThat(answer.sources()).containsExactly(hit);
        assertThat(answer.answer()).contains("page 12");
    }
}
