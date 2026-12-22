package com.krachelfahd.rag.service;

import com.krachelfahd.rag.model.SearchResult;
import com.krachelfahd.rag.store.KnowledgeStore;
import org.springframework.stereotype.Service;
import java.text.Normalizer;
import java.util.*;

@Service
public class TableSearchService {
    private final KnowledgeStore store;
    public TableSearchService(KnowledgeStore store) { this.store = store; }

    public List<SearchResult> search(String question) {
        String q = normalize(question);
        String operation = q.contains("retrait") || q.contains("retirer") || q.contains("dab") ? "retrait dab"
            : q.contains("paiement") || q.contains("payer") ? "paiement carte"
            : q.contains("virement") ? "virement sortant"
            : q.contains("depot") ? "depot especes" : "";
        if (operation.isEmpty()) return List.of();
        String account = q.contains("essentiel") ? "courant essentiel"
            : q.contains("premium") ? "courant premium"
            : q.matches(".*\\bpro\\b.*") ? "courant pro"
            : q.contains("epargne") ? "epargne plus" : "";
        return store.tableRows().stream().filter(hit -> {
            String text = normalize(hit.chunk().text());
            return text.contains(operation) && (account.isEmpty() || text.contains(account));
        }).limit(10).toList();
    }

    static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip();
    }
}
