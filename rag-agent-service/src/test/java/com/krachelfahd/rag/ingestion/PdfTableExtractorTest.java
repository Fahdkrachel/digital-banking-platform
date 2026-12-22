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

    @Test void handlesVerticallyCenteredHeadersAndWrappedCells() throws Exception {
        try (var document = new PDDocument()) {
            var page = new PDPage();
            document.addPage(page);
            try (var stream = new PDPageContentStream(document, page)) {
                write(stream, 30, 700, "Type de compte");
                write(stream, 150, 700, "Retrait DAB / jour");
                write(stream, 280, 700, "Paiement carte / jour");
                write(stream, 410, 700, "Virement sortant / jour");
                write(stream, 530, 705, "Dépôt espèces");
                write(stream, 530, 695, "sans justificatif");
                write(stream, 30, 675, "Courant Pro");
                write(stream, 150, 675, "15 000 MAD");
                write(stream, 280, 675, "100 000 MAD");
                write(stream, 410, 675, "500 000 MAD");
                write(stream, 530, 675, "50 000 MAD");
                write(stream, 30, 655, "Épargne Plus");
                write(stream, 150, 655, "Sans objet");
                write(stream, 280, 655, "Sans objet");
                write(stream, 410, 660, "100 000 MAD");
                write(stream, 410, 650, "courant du titulaire");
                write(stream, 530, 655, "50 000 MAD");
            }
            var chunks = new PdfTableExtractor().extract(document, "base.pdf", 1);
            assertThat(chunks).anySatisfy(chunk ->
                assertThat(chunk.text()).contains("Épargne Plus", "Virement sortant", "100 000 MAD", "courant du titulaire"));
            assertThat(chunks).anySatisfy(chunk ->
                assertThat(chunk.text()).contains("Courant Pro", "Virement sortant", "500 000 MAD"));
        }
    }

    @Test void extractsPageFiveLimitsTableWithMetadata() throws Exception {
        try (var document = new PDDocument()) {
            for (int p = 1; p <= 5; p++) document.addPage(new PDPage());
            var page5 = document.getPage(4);
            try (var stream = new PDPageContentStream(document, page5)) {
                write(stream, 30, 700, "Type de compte");
                write(stream, 150, 700, "Retrait DAB / jour");
                write(stream, 280, 700, "Paiement carte / jour");
                write(stream, 410, 700, "Virement sortant / jour");
                write(stream, 530, 700, "Dépôt espèces");
                write(stream, 30, 684, "Courant Essentiel");
                write(stream, 150, 684, "3 000 MAD");
                write(stream, 280, 684, "10 000 MAD");
                write(stream, 410, 684, "20 000 MAD");
                write(stream, 530, 684, "50 000 MAD");
            }
            var chunks = new PdfTableExtractor().extract(document, "Knowledge_Base.pdf", 5);

            assertThat(chunks).hasSize(4);
            assertThat(chunks).allSatisfy(chunk -> {
                assertThat(chunk.document()).isEqualTo("Knowledge_Base.pdf");
                assertThat(chunk.page()).isEqualTo(5);
                assertThat(chunk.kind()).isEqualTo("TABLE_ROW");
            });
            assertThat(chunks).anySatisfy(chunk ->
                assertThat(chunk.text()).contains("Courant Essentiel", "Retrait DAB / jour", "3 000 MAD"));
        }
    }

    private static void write(PDPageContentStream stream, float x, float y, String text) throws Exception {
        stream.beginText();
        stream.setFont(PDType1Font.HELVETICA, 8);
        stream.newLineAtOffset(x, y);
        stream.showText(text);
        stream.endText();
    }
}