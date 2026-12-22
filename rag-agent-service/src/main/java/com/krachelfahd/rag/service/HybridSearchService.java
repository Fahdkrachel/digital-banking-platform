package com.krachelfahd.rag.service;

import com.krachelfahd.rag.embedding.EmbeddingService;
import com.krachelfahd.rag.model.KnowledgeChunk;
import com.krachelfahd.rag.model.SearchResult;
import com.krachelfahd.rag.store.KnowledgeStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class HybridSearchService {
    private static final Pattern REFERENCE = Pattern.compile("\\bREG-\\d{3}\\b", Pattern.CASE_INSENSITIVE);
    private final EmbeddingService embeddings;
    private final KnowledgeStore store;
    private final double minSimilarity;
    private final TableSearchService tables;

    public HybridSearchService(EmbeddingService embeddings, KnowledgeStore store,
            @Value("${rag.search.min-similarity:0.75}") double minSimilarity, TableSearchService tables) {
        this.embeddings = embeddings; this.store = store; this.minSimilarity = minSimilarity; this.tables = tables;
    }

    public List<SearchResult> search(String question) {
        var exact = new ArrayList<SearchResult>();
        var matcher = REFERENCE.matcher(question);
        Set<String> seen = new HashSet<>();
        while (matcher.find()) {
            String ref = matcher.group().toUpperCase(Locale.ROOT);
            if (seen.add(ref)) exact.addAll(store.searchReference(ref, 5));
        }
        var words = store.searchWords(question, 10);
        var semantic = store.search(embeddings.queryVector(question), 10).stream()
            .filter(hit -> hit.score() >= minSimilarity).toList();
        return fuse(exact, words, semantic, tables.search(question), 3);
    }

    // Reciprocal rank fusion combines rankings without comparing incompatible scores.
    static List<SearchResult> fuse(List<SearchResult> exact, List<SearchResult> words,
                                   List<SearchResult> semantic, int limit) {
        return fuse(exact, words, semantic, List.of(), limit);
    }

    static List<SearchResult> fuse(List<SearchResult> exact, List<SearchResult> words,
            List<SearchResult> semantic, List<SearchResult> tables, int limit) {
        Map<KnowledgeChunk, Double> ranks = new LinkedHashMap<>();
        Map<KnowledgeChunk, SearchResult> results = new LinkedHashMap<>();
        for (var list : List.of(exact, tables, words, semantic)) {
            Set<KnowledgeChunk> inList = new HashSet<>();
            for (int i = 0; i < list.size(); i++) {
                var hit = list.get(i);
                if (!inList.add(hit.chunk())) continue;
                results.putIfAbsent(hit.chunk(), hit);
                ranks.merge(hit.chunk(), 1.0 / (60 + i + 1), Double::sum);
            }
        }
        Set<KnowledgeChunk> references = new HashSet<>();
        exact.forEach(hit -> references.add(hit.chunk()));
        Set<KnowledgeChunk> tableMatches = new HashSet<>();
        tables.forEach(hit -> tableMatches.add(hit.chunk()));
        return results.keySet().stream().sorted(Comparator
            .<KnowledgeChunk, Boolean>comparing(references::contains).reversed()
            .thenComparing(Comparator.<KnowledgeChunk, Boolean>comparing(tableMatches::contains).reversed())
            .thenComparing(Comparator.comparingDouble((KnowledgeChunk chunk) -> ranks.get(chunk)).reversed()))
            .limit(limit).map(results::get).toList();
    }
}
