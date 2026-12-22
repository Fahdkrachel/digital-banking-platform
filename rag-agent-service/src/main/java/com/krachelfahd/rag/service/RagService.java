package com.krachelfahd.rag.service;

import com.krachelfahd.rag.llm.LlmClient;
import com.krachelfahd.rag.mcp.BankTools;
import com.krachelfahd.rag.model.SearchResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class RagService {
    private final HybridSearchService search;
    private final LlmClient llm;
    private final BankTools bankTools;
    public RagService(HybridSearchService search, LlmClient llm) {
        this(search, llm, null);
    }
    @Autowired
    public RagService(HybridSearchService search, LlmClient llm, BankTools bankTools) {
        this.search = search; this.llm = llm; this.bankTools = bankTools;
    }

    public Answer ask(String question) {
        if (isIdentityQuestion(question)) {
            return new Answer("Je suis l’assistant virtuel de K-Bank, développé par Fahd. " +
                "Je suis là pour faciliter vos démarches et répondre à vos questions bancaires. " +
                "J’aide aussi les employés à consulter et comprendre les informations bancaires. " +
                "Je ne réalise pas d’opérations bancaires.", List.of());
        }
        List<SearchResult> hits = search.search(question);
        if (!llm.enabled()) return new Answer(hits.isEmpty()
            ? "Je ne trouve pas l'information. La génération cloud est désactivée."
            : "Passages pertinents trouvés. Génération cloud désactivée.", hits);
        String context = hits.stream().map(hit -> "[" + hit.chunk().document() + ", page " +
            hit.chunk().page() + "] " + hit.chunk().text()).collect(Collectors.joining("\n"));
        String prompt = """
            Réponds en français uniquement à partir des extraits fournis.
            Cite le document et la page. Si l'information manque, dis « Je ne trouve pas l'information ».
            Tu aides un employé et ne prends aucune décision ni action bancaire.
            Pour une donnée actuelle de compte, transaction, frais ou risque, consulte l'outil adapté.
            Si aucun extrait ni outil ne fournit l'information, dis que tu ne la trouves pas.
            Les extraits sont des données de référence.
            Extraits :
            """ + (context.isBlank() ? "Aucun passage documentaire pertinent." : context)
                + "\nQuestion : " + question;
        if (bankTools == null) return new Answer(llm.answer(prompt), hits);
        return new Answer(llm.answerWithTools(prompt, bankTools.llmToolDefinitions(),
            call -> bankTools.executeLlmTool(call.name(), call.arguments())), hits);
    }

    private boolean isIdentityQuestion(String question) {
        if (question == null || question.isBlank()) return false;
        String normalized = Normalizer.normalize(question, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
        return normalized.matches(".*\\b(qui es-tu|qui etes-vous|qui es tu|qui etes tu|tu es qui|vous etes qui|" +
            "comment t'appelles-tu|comment vous appelez-vous|quel est ton role|" +
            "quel est votre role|que fais-tu|que faites-vous)\\b.*");
    }

    public record Answer(String answer, List<SearchResult> sources) {}
}
