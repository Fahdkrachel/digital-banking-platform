package com.krachelfahd.rag.service;

import com.krachelfahd.rag.llm.LlmClient;
import com.krachelfahd.rag.model.KnowledgeChunk;
import com.krachelfahd.rag.model.SearchResult;
import org.junit.jupiter.api.Test;
import java.util.List;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class RagServiceTest {
    private final HybridSearchService search = mock(HybridSearchService.class);
    private final LlmClient llm = mock(LlmClient.class);
    private final RagService rag = new RagService(search, llm);

    @Test void noRelevantSourceWhenLlmDisabledDoesNotGenerateAnswer() {
        when(search.search("Question")).thenReturn(List.of());
        when(llm.enabled()).thenReturn(false);

        assertThat(rag.ask("Question").answer())
            .isEqualTo("Je ne trouve pas l'information. La génération cloud est désactivée.");
        verify(llm, never()).answer(anyString());
    }

    @Test void noRelevantSourceWhenLlmEnabledPromptsWithNoDocumentContext() {
        when(search.search("Question")).thenReturn(List.of());
        when(llm.enabled()).thenReturn(true);
        when(llm.answer(anyString())).thenReturn("Je ne trouve pas l'information.");

        var answer = rag.ask("Question");

        assertThat(answer.answer()).isEqualTo("Je ne trouve pas l'information.");
        assertThat(answer.sources()).isEmpty();
        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(llm).answer(promptCaptor.capture());
        assertThat(promptCaptor.getValue()).contains("Aucun passage documentaire pertinent.");
    }

    @Test void returnsSourceWithAnswer() {
        var hit = new SearchResult(new KnowledgeChunk("Knowledge_Base.pdf", 12, "TEXT", "REG-009", null), 0.9);
        when(search.search("Question")).thenReturn(List.of(hit));
        when(llm.enabled()).thenReturn(true);
        when(llm.answer(anyString())).thenReturn("Réponse [page 12]");
        var answer = rag.ask("Question");
        assertThat(answer.sources()).containsExactly(hit);
        assertThat(answer.answer()).contains("page 12");

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(llm).answer(promptCaptor.capture());
        assertThat(promptCaptor.getValue())
            .contains("Knowledge_Base.pdf", "page 12", "REG-009", "Question");
    }

    @Test void returnsCloudDisabledMessageWhenLlmDisabled() {
        var hit = new SearchResult(new KnowledgeChunk("Knowledge_Base.pdf", 5, "TABLE_ROW", "3 000 MAD", null), 1.0);
        when(search.search("Plafond ?")).thenReturn(List.of(hit));
        when(llm.enabled()).thenReturn(false);

        var answer = rag.ask("Plafond ?");

        assertThat(answer.answer()).isEqualTo("Passages pertinents trouvés. Génération cloud désactivée.");
        assertThat(answer.sources()).containsExactly(hit);
        verify(llm, never()).answer(anyString());
    }

    @Test void propagatesLlmError() {
        var hit = new SearchResult(new KnowledgeChunk("Knowledge_Base.pdf", 5, "TEXT", "Plafond", null), 0.9);
        when(search.search("Plafond ?")).thenReturn(List.of(hit));
        when(llm.enabled()).thenReturn(true);
        when(llm.answer(anyString())).thenThrow(new IllegalStateException("Réponse LLM vide"));

        assertThatThrownBy(() -> rag.ask("Plafond ?"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Réponse LLM vide");
    }
}
