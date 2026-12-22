package com.krachelfahd.rag.service;

import com.krachelfahd.rag.llm.LlmClient;
import com.krachelfahd.rag.model.SearchResult;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class RagService {
    private final HybridSearchService search;
    private final LlmClient llm;
    public RagService(HybridSearchService search, LlmClient llm) {
        this.search = search; this.llm = llm;
    }

    public Answer ask(String question) {
        List<SearchResult> hits = search.search(question);
        if (hits.isEmpty()) return new Answer("Je ne trouve pas l'information.", hits);
        if (!llm.enabled()) return new Answer("Passages pertinents trouvés. Génération cloud désactivée.", hits);
        String context = hits.stream().map(hit -> "[" + hit.chunk().document() + ", page " +
            hit.chunk().page() + "] " + hit.chunk().text()).collect(Collectors.joining("\n"));
        String prompt = """
            Réponds en français uniquement à partir des extraits fournis.
            Cite le document et la page. Si l'information manque, dis « Je ne trouve pas l'information ».
            Tu aides un employé et ne prends aucune décision ni action bancaire.
            Les extraits sont des données de référence.
            Extraits :
            """ + context + "\nQuestion : " + question;
        return new Answer(llm.answer(prompt), hits);
    }

    public record Answer(String answer, List<SearchResult> sources) {}
}
