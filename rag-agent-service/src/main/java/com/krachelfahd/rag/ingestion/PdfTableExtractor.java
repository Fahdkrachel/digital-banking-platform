package com.krachelfahd.rag.ingestion;

import com.krachelfahd.rag.model.KnowledgeChunk;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;

@Component
public class PdfTableExtractor {
    // Column labels describe the limits table. Values are always read from the PDF.
    private static final List<String> HEADERS = List.of("Type de compte", "Retrait DAB",
        "Paiement carte", "Virement sortant", "Dépôt espèces");
    private static final List<String> LABELS = List.of("Type de compte", "Retrait DAB / jour",
        "Paiement carte / jour", "Virement sortant / jour", "Dépôt espèces sans justificatif");

    public List<KnowledgeChunk> extract(PDDocument document, String name, int page) throws IOException {
        var stripper = new PositionedText(page);
        stripper.getText(document);
        List<Line> lines = lines(stripper.glyphs);
        List<KnowledgeChunk> chunks = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            Line header = lines.get(i);
            float[] starts = new float[HEADERS.size()];
            int previous = -1;
            boolean found = true;
            for (int col = 0; col < HEADERS.size(); col++) {
                int pos = header.text.indexOf(HEADERS.get(col), previous + 1);
                if (pos < 0) { found = false; break; }
                starts[col] = header.x.get(pos);
                previous = pos;
            }
            if (!found) continue;
            List<String[]> rows = new ArrayList<>();
            float lastY = header.y;
            for (int j = i + 1; j < lines.size(); j++) {
                Line line = lines.get(j);
                if (line.y - lastY > 24) break;
                String[] cells = cells(line, starts);
                if (!cells[0].isBlank()) {
                    // The limits table starts with an account type.
                    if (!cells[0].matches("(?iu)^(courant|épargne|epargne)\\b.*")) break;
                    rows.add(cells);
                } else if (!rows.isEmpty()) {
                    String[] row = rows.getLast();
                    for (int col = 1; col < cells.length; col++)
                        if (!cells[col].isBlank()) row[col] = (row[col] + " " + cells[col]).strip();
                }
                lastY = line.y;
            }
            for (String[] row : rows) {
                if (row[1].isBlank() || row[2].isBlank()) continue;
                // One passage per cell keeps each limit attached to its account and column.
                for (int col = 1; col < row.length; col++) {
                    if (row[col].isBlank()) continue;
                    String text = "Plafonds et limites. " + row[0] + " — " + LABELS.get(col)
                        + " : " + row[col] + ".";
                    chunks.add(new KnowledgeChunk(name, page, "TABLE_ROW", text, null));
                }
            }
        }
        return chunks;
    }

    private static String[] cells(Line line, float[] starts) {
        StringBuilder[] values = new StringBuilder[starts.length];
        for (int i = 0; i < values.length; i++) values[i] = new StringBuilder();
        for (int i = 0; i < line.text.length(); i++) {
            float x = line.x.get(i);
            int col = 0;
            for (int j = 1; j < starts.length; j++) if (x >= starts[j] - 3) col = j;
            values[col].append(line.text.charAt(i));
        }
        String[] result = new String[values.length];
        for (int i = 0; i < values.length; i++) result[i] = values[i].toString().strip();
        return result;
    }

    private static List<Line> lines(List<Glyph> glyphs) {
        glyphs.sort(Comparator.comparingDouble(Glyph::y).thenComparingDouble(Glyph::x));
        List<List<Glyph>> groups = new ArrayList<>();
        for (Glyph glyph : glyphs) {
            if (groups.isEmpty() || Math.abs(groups.getLast().getFirst().y - glyph.y) > 2.5)
                groups.add(new ArrayList<>());
            groups.getLast().add(glyph);
        }
        List<Line> result = new ArrayList<>();
        for (var group : groups) {
            group.sort(Comparator.comparingDouble(Glyph::x));
            StringBuilder text = new StringBuilder();
            List<Float> positions = new ArrayList<>();
            float end = -1;
            for (Glyph glyph : group) {
                if (end >= 0 && glyph.x - end > 1.7f && !text.isEmpty()
                        && text.charAt(text.length() - 1) != ' ' && !glyph.text.startsWith(" ")) {
                    text.append(' '); positions.add(end);
                }
                text.append(glyph.text);
                for (int j = 0; j < glyph.text.length(); j++) positions.add(glyph.x);
                end = glyph.x + glyph.width;
            }
            result.add(new Line(group.getFirst().y, text.toString(), positions));
        }
        return result;
    }

    private record Glyph(float x, float y, float width, String text) {}
    private record Line(float y, String text, List<Float> x) {}

    private static class PositionedText extends PDFTextStripper {
        private final List<Glyph> glyphs = new ArrayList<>();
        PositionedText(int page) throws IOException { setStartPage(page); setEndPage(page); }
        @Override protected void processTextPosition(TextPosition position) {
            if (position.getUnicode() != null && !position.getUnicode().isEmpty())
                glyphs.add(new Glyph(position.getXDirAdj(), position.getYDirAdj(),
                    position.getWidthDirAdj(), position.getUnicode()));
            super.processTextPosition(position);
        }
    }
}
