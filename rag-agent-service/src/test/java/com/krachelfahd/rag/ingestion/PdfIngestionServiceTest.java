package com.krachelfahd.rag.ingestion;

import com.krachelfahd.rag.embedding.EmbeddingService;
import com.krachelfahd.rag.llm.LlmClient;
import com.krachelfahd.rag.model.KnowledgeChunk;
import com.krachelfahd.rag.store.KnowledgeStore;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PdfIngestionServiceTest {

    @Mock
    private TextChunker chunker;

    @Mock
    private EmbeddingService embeddings;

    @Mock
    private KnowledgeStore store;

    @Mock
    private LlmClient llm;

    @Mock
    private PdfTableExtractor tables;

    private Resource samplePdfResource(String filename) throws Exception {
        var out = new ByteArrayOutputStream();
        try (var doc = new PDDocument()) {
            var page = new PDPage();
            doc.addPage(page);
            try (var stream = new PDPageContentStream(doc, page)) {
                stream.beginText();
                stream.setFont(PDType1Font.HELVETICA, 10);
                stream.newLineAtOffset(50, 700);
                stream.showText("Plafond de retrait Courant Essentiel : 3 000 MAD");
                stream.endText();
            }
            doc.save(out);
        }
        return new ByteArrayResource(out.toByteArray()) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
    }

    @Test
    void ingest_extractsTextAndTableChunksAndPreservesMetadata() throws Exception {
        Resource pdf = samplePdfResource("Knowledge_Base.pdf");
        var service = new PdfIngestionService(pdf, chunker, embeddings, store, llm, tables);
        var tableChunk = new KnowledgeChunk("Knowledge_Base.pdf", 1, "TABLE_ROW",
                "Plafonds et limites. Courant Essentiel — Retrait DAB / jour : 3 000 MAD.", null);

        when(chunker.split(anyString())).thenReturn(List.of("Plafond de retrait Courant Essentiel : 3 000 MAD"));
        when(tables.extract(any(PDDocument.class), eq("Knowledge_Base.pdf"), eq(1)))
                .thenReturn(List.of(tableChunk));
        when(embeddings.passageVector(anyString())).thenReturn("[0.1,0.2]");

        var result = service.ingest(false);

        assertThat(result.document()).isEqualTo("Knowledge_Base.pdf");
        assertThat(result.chunks()).isEqualTo(2);
        assertThat(result.imagesDescribed()).isFalse();

        verify(store).removeDocument("Knowledge_Base.pdf");
        ArgumentCaptor<KnowledgeChunk> saved = ArgumentCaptor.forClass(KnowledgeChunk.class);
        verify(store, times(2)).save(saved.capture(), eq("[0.1,0.2]"));

        assertThat(saved.getAllValues()).extracting(
                KnowledgeChunk::document,
                KnowledgeChunk::page,
                KnowledgeChunk::kind
        ).containsExactly(
                org.assertj.core.groups.Tuple.tuple("Knowledge_Base.pdf", 1, "TEXT"),
                org.assertj.core.groups.Tuple.tuple("Knowledge_Base.pdf", 1, "TABLE_ROW")
        );
    }

    @Test
    void ingest_throwsWhenImageDescriptionRequestedWithDisabledLlm() throws Exception {
        Resource pdf = samplePdfResource("Knowledge_Base.pdf");
        var service = new PdfIngestionService(pdf, chunker, embeddings, store, llm, tables);
        when(llm.enabled()).thenReturn(false);

        assertThatThrownBy(() -> service.ingest(true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("LLM non activé");
        verifyNoInteractions(store);
    }
}
