package com.krachelfahd.rag.service;

import com.krachelfahd.rag.model.KnowledgeChunk;
import com.krachelfahd.rag.model.SearchResult;
import com.krachelfahd.rag.store.KnowledgeStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TableSearchServiceTest {

    @Mock
    private KnowledgeStore store;

    @InjectMocks
    private TableSearchService service;

    @Test
    void search_matchesEssentielWithdrawalLimitRow() {
        var essentielWithdrawal = new SearchResult(new KnowledgeChunk(
                "Knowledge_Base.pdf", 5, "TABLE_ROW",
                "Plafonds et limites. Courant Essentiel — Retrait DAB / jour : 3 000 MAD.", null), 1.0);
        var essentielCard = new SearchResult(new KnowledgeChunk(
                "Knowledge_Base.pdf", 5, "TABLE_ROW",
                "Plafonds et limites. Courant Essentiel — Paiement carte / jour : 10 000 MAD.", null), 1.0);
        var premiumWithdrawal = new SearchResult(new KnowledgeChunk(
                "Knowledge_Base.pdf", 5, "TABLE_ROW",
                "Plafonds et limites. Courant Premium — Retrait DAB / jour : 8 000 MAD.", null), 1.0);

        when(store.tableRows()).thenReturn(List.of(essentielWithdrawal, essentielCard, premiumWithdrawal));

        List<SearchResult> hits = service.search("Quel est le plafond de retrait du compte Essentiel ?");

        assertThat(hits).containsExactly(essentielWithdrawal);
    }

    @Test
    void search_returnsEmptyWithoutQueryingStoreWhenNoOperationRecognized() {
        assertThat(service.search("Quels sont les horaires d'ouverture ?")).isEmpty();
        verifyNoInteractions(store);
    }
}
