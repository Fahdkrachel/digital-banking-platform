package com.krachelfahd.rag.ingestion;

import com.krachelfahd.rag.embedding.EmbeddingService;
import com.krachelfahd.rag.llm.LlmClient;
import com.krachelfahd.rag.model.KnowledgeChunk;
import com.krachelfahd.rag.store.KnowledgeStore;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Service
public class PdfIngestionService {
    private final Resource pdf;
    private final TextChunker chunker;
    private final EmbeddingService embeddings;
    private final KnowledgeStore store;
    private final LlmClient llm;
    private final PdfTableExtractor tables;

    public PdfIngestionService(@Value("${rag.document}") Resource pdf, TextChunker chunker,
            EmbeddingService embeddings, KnowledgeStore store, LlmClient llm, PdfTableExtractor tables) {
        this.pdf = pdf; this.chunker = chunker; this.embeddings = embeddings;
        this.store = store; this.llm = llm; this.tables = tables;
    }

    @Transactional
    public IngestionResult ingest(boolean describeImages) throws IOException {
        if (describeImages && !llm.enabled()) throw new IllegalStateException("LLM non activé");
        String document = pdf.getFilename() == null ? "Knowledge_Base.pdf" : pdf.getFilename();
        List<KnowledgeChunk> chunks = new ArrayList<>();
        try (var input = pdf.getInputStream(); var pdfDocument = PDDocument.load(input)) {
            PDFTextStripper stripper = new PDFTextStripper();
            for (int page = 1; page <= pdfDocument.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                for (String part : chunker.split(stripper.getText(pdfDocument)))
                    chunks.add(new KnowledgeChunk(document, page, "TEXT", part, null));
                chunks.addAll(tables.extract(pdfDocument, document, page));
                if (!describeImages) continue;
                var resources = pdfDocument.getPage(page - 1).getResources();
                if (resources == null) continue;
                int index = 0;
                for (var name : resources.getXObjectNames()) {
                    if (resources.getXObject(name) instanceof PDImageXObject image) {
                        index++;
                        var output = new ByteArrayOutputStream();
                        ImageIO.write(image.getImage(), "png", output);
                        String description = llm.describe(Base64.getEncoder().encodeToString(output.toByteArray()));
                        chunks.add(new KnowledgeChunk(document, page, "IMAGE_DESCRIPTION", description,
                            "page:" + page + "/image:" + index));
                    }
                }
            }
        }
        store.removeDocument(document);
        for (KnowledgeChunk chunk : chunks) store.save(chunk, embeddings.passageVector(chunk.text()));
        var tableChunks = chunks.stream().filter(chunk -> chunk.kind().equals("TABLE_ROW")).toList();
        var tablePages = tableChunks.stream().map(KnowledgeChunk::page).distinct().sorted().toList();
        return new IngestionResult(document, chunks.size(), describeImages, tableChunks.size(), tablePages);
    }

    public record IngestionResult(String document, int chunks, boolean imagesDescribed,
                                  int tableRows, List<Integer> tablePages) {}
}
