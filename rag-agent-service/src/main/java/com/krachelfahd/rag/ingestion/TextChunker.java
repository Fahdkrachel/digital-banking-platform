package com.krachelfahd.rag.ingestion;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class TextChunker {
    // Split by paragraphs first, then by character length for oversized paragraphs.
    public List<String> split(String text) {
        String normalized = text == null ? "" : text.strip();
        if (normalized.isEmpty()) return List.of();
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < normalized.length()) {
            int end = Math.min(start + 1000, normalized.length());
            if (end < normalized.length()) {
                int boundary = normalized.lastIndexOf(' ', end);
                if (boundary > start + 500) end = boundary;
            }
            chunks.add(normalized.substring(start, end).strip());
            if (end == normalized.length()) break;
            start = Math.max(start + 1, end - 100);
        }
        return chunks;
    }
}

