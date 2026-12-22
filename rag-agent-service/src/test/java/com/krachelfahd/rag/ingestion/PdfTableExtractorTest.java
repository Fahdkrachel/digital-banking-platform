package com.krachelfahd.rag.ingestion;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class PdfTableExtractorTest {
    @Test void associatesWithdrawalLimitWithTheCorrectAccount() throws Exception {
        try (var document = new PDDocument()) {
            var page = new PDPage();
            document.addPage(page);
            try (var stream = new PDPageContentStream(document, page)) {
                String[] header = {"Type de compte", "Retrait DAB / jour", "Paiement carte / jour",
                    "Virement sortant / jour", "Dépôt espèces"};
                String[] row = {"Courant Essentiel", "3 000 MAD", "10 000 MAD", "20 000 MAD", "50 000 MAD"};
                float[] x = {30, 150, 280, 410, 530};
                for (int i = 0; i < x.length; i++) {
                    stream.beginText();
                    stream.setFont(PDType1Font.HELVETICA, 8);
                    stream.newLineAtOffset(x[i], 700);
                    stream.showText(header[i]);
                    stream.endText();
                    stream.beginText();
                    stream.setFont(PDType1Font.HELVETICA, 8);
                    stream.newLineAtOffset(x[i], 685);
                    stream.showText(row[i]);
                    stream.endText();
                }
            }
            var chunks = new PdfTableExtractor().extract(document, "base.pdf", 1);
            assertThat(chunks).anySatisfy(chunk -> {
                assertThat(chunk.kind()).isEqualTo("TABLE_ROW");
                assertThat(chunk.text()).contains("Courant Essentiel", "Retrait DAB", "3 000 MAD");
            });
        }
    }
}
