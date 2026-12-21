package com.krachelfahd.rag.store;

import com.krachelfahd.rag.model.KnowledgeChunk;
import com.krachelfahd.rag.model.SearchResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public class KnowledgeStore {
    private final JdbcTemplate jdbc;
    public KnowledgeStore(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void initialize() {
        jdbc.execute("CREATE EXTENSION IF NOT EXISTS vector");
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS rag_chunks (
              id BIGSERIAL PRIMARY KEY, document TEXT NOT NULL, page_number INTEGER NOT NULL,
              kind TEXT NOT NULL, content TEXT NOT NULL, image_path TEXT, embedding vector(384) NOT NULL)
            """);
    }

    public void removeDocument(String document) {
        jdbc.update("DELETE FROM rag_chunks WHERE document = ?", document);
    }

    public void save(KnowledgeChunk chunk, String vector) {
        jdbc.update("""
            INSERT INTO rag_chunks(document,page_number,kind,content,image_path,embedding)
            VALUES (?,?,?,?,?,CAST(? AS vector))
            """, chunk.document(), chunk.page(), chunk.kind(), chunk.text(), chunk.imagePath(), vector);
    }

    public List<SearchResult> search(String vector, int limit) {
        return jdbc.query("""
            SELECT document,page_number,kind,content,image_path,1-(embedding <=> CAST(? AS vector)) AS score
            FROM rag_chunks ORDER BY embedding <=> CAST(? AS vector) LIMIT ?
            """, (rs, row) -> new SearchResult(new KnowledgeChunk(rs.getString("document"),
                rs.getInt("page_number"), rs.getString("kind"), rs.getString("content"),
                rs.getString("image_path")), rs.getDouble("score")), vector, vector, limit);
    }
}

