package com.krachelfahd.rag.store;

import com.krachelfahd.rag.embedding.EmbeddingService;
import com.krachelfahd.rag.model.KnowledgeChunk;
import com.krachelfahd.rag.model.SearchResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public class KnowledgeStore {
    private final JdbcTemplate jdbc;
    private final RowMapper<SearchResult> mapper = (rs, row) -> new SearchResult(
        new KnowledgeChunk(rs.getString("document"), rs.getInt("page_number"), rs.getString("kind"),
            rs.getString("content"), rs.getString("image_path")), rs.getDouble("score"));
    public KnowledgeStore(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void initialize() {
        jdbc.execute("CREATE EXTENSION IF NOT EXISTS vector");
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS rag_chunks (
              id BIGSERIAL PRIMARY KEY, document TEXT NOT NULL, page_number INTEGER NOT NULL,
              kind TEXT NOT NULL, content TEXT NOT NULL, image_path TEXT, embedding vector(384) NOT NULL)
            """);
        jdbc.execute("ALTER TABLE rag_chunks ADD COLUMN IF NOT EXISTS embedding_model TEXT NOT NULL DEFAULT 'minilm-v1'");
    }

    public void removeDocument(String document) {
        jdbc.update("DELETE FROM rag_chunks WHERE document = ?", document);
    }

    public void save(KnowledgeChunk chunk, String vector) {
        jdbc.update("""
            INSERT INTO rag_chunks(document,page_number,kind,content,image_path,embedding,embedding_model)
            VALUES (?,?,?,?,?,CAST(? AS vector),?)
            """, chunk.document(), chunk.page(), chunk.kind(), chunk.text(), chunk.imagePath(), vector,
                EmbeddingService.MODEL_ID);
    }

    public List<SearchResult> search(String vector, int limit) {
        return jdbc.query("""
            SELECT document,page_number,kind,content,image_path,1-(embedding <=> CAST(? AS vector)) AS score
            FROM rag_chunks WHERE embedding_model = ?
            ORDER BY embedding <=> CAST(? AS vector) LIMIT ?
            """, mapper, vector, EmbeddingService.MODEL_ID, vector, limit);
    }

    public List<SearchResult> searchWords(String question, int limit) {
        String query = lexicalQuery(question);
        if (query.isBlank()) return List.of();
        return jdbc.query("""
            SELECT document,page_number,kind,content,image_path,
              ts_rank_cd(to_tsvector('french',content), websearch_to_tsquery('french',?)) AS score
            FROM rag_chunks WHERE embedding_model = ?
              AND to_tsvector('french',content) @@ websearch_to_tsquery('french',?)
            ORDER BY score DESC, id LIMIT ?
            """, mapper, query, EmbeddingService.MODEL_ID, query, limit);
    }

    static String lexicalQuery(String question) {
        var stop = java.util.Set.of("quel", "quelle", "quels", "quelles", "est", "sont", "le", "la", "les",
            "de", "du", "des", "un", "une", "au", "aux", "pour", "par", "ce", "cet", "cette", "ces",
            "en", "et", "ou", "dans", "sur", "comment", "combien", "compte", "comptes", "l", "d");
        return java.util.Arrays.stream(question.toLowerCase(java.util.Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
            .filter(word -> word.length() > 1 && !stop.contains(word))
            .distinct().limit(20).collect(java.util.stream.Collectors.joining(" OR "));
    }
    public List<SearchResult> searchReference(String reference, int limit) {
        String pattern = "\\m" + reference + "\\M";
        return jdbc.query("""
            SELECT document,page_number,kind,content,image_path,1.0 AS score
            FROM rag_chunks WHERE embedding_model = ? AND content ~* ?
            ORDER BY page_number,id LIMIT ?
            """, mapper, EmbeddingService.MODEL_ID, pattern, limit);
    }

    public List<SearchResult> tableRows() {
        return jdbc.query("""
            SELECT document,page_number,kind,content,image_path,1.0 AS score
            FROM rag_chunks WHERE embedding_model = ? AND kind = 'TABLE_ROW'
            ORDER BY page_number,id LIMIT 5000
            """, mapper, EmbeddingService.MODEL_ID);
    }
}