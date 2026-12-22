package com.krachelfahd.rag.ingestion;

import com.krachelfahd.rag.model.KnowledgeChunk;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.util.*;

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
        for (Line anchor : lines) {
            int first = anchor.text.indexOf(HEADERS.getFirst());
            if (first < 0) continue;
            float[] starts = new float[HEADERS.size()];
            starts[0] = anchor.x.get(first);
            float headerBottom = anchor.y;
            boolean found = true;
            for (int col = 1; col < HEADERS.size(); col++) {
                Line match = null;
                int offset = -1;
                for (Line line : lines) {
                    if (Math.abs(line.y - anchor.y) > 8) continue;
                    int pos = line.text.indexOf(HEADERS.get(col));
                    if (pos >= 0 && line.x.get(pos) > starts[col - 1] + 3) {
                        match = line; offset = pos; break;
                    }
                }
                if (match == null) { found = false; break; }
                starts[col] = match.x.get(offset);
                headerBottom = Math.max(headerBottom, match.y);
            }
            if (!found) continue;

            // Account names anchor rows even when adjacent cells wrap above/below them.
            List<Line> region = new ArrayList<>();
            List<Line> accounts = new ArrayList<>();
            float previousY = headerBottom;
            for (Line line : lines) {
                if (line.y <= headerBottom + 8) continue;
                if (line.y - previousY > 24) {
                    if (!accounts.isEmpty()) break;
                    previousY = line.y;
                }
                String firstCell = cells(line, starts)[0];
                if (!firstCell.isBlank()) {
                    if (!firstCell.matches("(?iu)^(courant|épargne|epargne)\\b.*")) {
                        if (!accounts.isEmpty()) break;
                        continue;
                    }
                    accounts.add(line);
                }
                region.add(line);
                previousY = line.y;
            }
            for (int r = 0; r < accounts.size(); r++) {
                Line account = accounts.get(r);
                float lower = r == 0 ? account.y - 9 : (accounts.get(r - 1).y + account.y) / 2;
                float upper = r + 1 == accounts.size() ? account.y + 9
                    : (account.y + accounts.get(r + 1).y) / 2;
                String[] row = new String[starts.length];
                Arrays.fill(row, "");
                for (Line line : region) {
                    if (line.y < lower || line.y >= upper) continue;
                    String[] parts = cells(line, starts);
                    for (int col = 0; col < row.length; col++)
                        if (!parts[col].isBlank()) row[col] = (row[col] + " " + parts[col]).strip();
                }
                if (row[0].isBlank() || row[1].isBlank() || row[2].isBlank()) continue;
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
