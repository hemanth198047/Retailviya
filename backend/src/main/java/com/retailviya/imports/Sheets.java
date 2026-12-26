package com.retailviya.imports;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.retailviya.platform.ApiException;

/** Turns a supplier's CSV, XLSX or text PDF into rows of cells. Supplier files are untrusted data. */
final class Sheets {
    static final int MAX_ROWS = 2000;
    private static final int MAX_COLUMNS = 40;

    private Sheets() {
    }

    static List<List<String>> read(String name, byte[] bytes) {
        String lower = name.toLowerCase(Locale.ROOT);
        try {
            List<List<String>> rows;
            if (lower.endsWith(".csv")) {
                rows = csv(new String(bytes, StandardCharsets.UTF_8));
            } else if (lower.endsWith(".xlsx")) {
                rows = xlsx(bytes);
            } else if (lower.endsWith(".pdf")) {
                rows = pdf(bytes);
            } else {
                throw ApiException.badRequest("Use a .csv, .xlsx or .pdf file.");
            }
            rows.removeIf(r -> r.stream().allMatch(String::isBlank));
            if (rows.size() < 2) {
                throw ApiException.badRequest("No rows were found. The first row must be the column headings.");
            }
            if (rows.size() > MAX_ROWS + 1) {
                throw ApiException.badRequest("Split the file: at most " + MAX_ROWS + " rows at a time.");
            }
            if (rows.stream().anyMatch(r -> r.size() > MAX_COLUMNS)) {
                throw ApiException.badRequest("The file has more than " + MAX_COLUMNS + " columns.");
            }
            return rows;
        } catch (ApiException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw ApiException.badRequest("The file could not be read.");
        }
    }

    static List<List<String>> csv(String text) {
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length() && rows.size() <= MAX_ROWS + 1; i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c != '"') {
                    cell.append(c);
                } else if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = false;
                }
            } else if (c == '"' && cell.isEmpty()) {
                quoted = true;
            } else if (c == ',') {
                row.add(cell.toString().strip());
                cell.setLength(0);
            } else if (c == '\n') {
                row.add(cell.toString().strip());
                cell.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        if (!cell.isEmpty() || !row.isEmpty()) {
            row.add(cell.toString().strip());
            rows.add(row);
        }
        return rows;
    }

    private static List<List<String>> xlsx(byte[] bytes) throws IOException {
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            var format = new DataFormatter(Locale.ROOT);
            List<List<String>> rows = new ArrayList<>();
            for (Row r : book.getSheetAt(0)) {
                if (rows.size() > MAX_ROWS + 1) {
                    break;
                }
                List<String> cells = new ArrayList<>();
                for (int i = 0; i < Math.min(r.getLastCellNum(), MAX_COLUMNS + 1); i++) {
                    var cell = r.getCell(i);
                    cells.add(cell == null ? "" : format.formatCellValue(cell).strip());
                }
                rows.add(cells);
            }
            return rows;
        }
    }

    /** A text PDF has no real table structure: columns are split where there are tabs or wide gaps. */
    private static List<List<String>> pdf(byte[] bytes) throws IOException {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            if (doc.getNumberOfPages() > 100) {
                throw ApiException.badRequest("The PDF has more than 100 pages.");
            }
            var stripper = new ColumnStripper();
            stripper.setSortByPosition(true);
            stripper.setWordSeparator(" ");
            List<List<String>> rows = new ArrayList<>();
            for (String line : stripper.getText(doc).split("\\R")) {
                if (!line.isBlank()) {
                    rows.add(new ArrayList<>(List.of(line.strip().split("\\s*\\t\\s*|\\s{2,}|\\s*\\|\\s*"))));
                }
            }
            return rows;
        }
    }

    /** Writes a tab where the text on one line leaves a gap much wider than a space: that is a column break. */
    private static final class ColumnStripper extends PDFTextStripper {
        private float end = Float.NaN;
        private float line;

        ColumnStripper() throws IOException {
        }

        @Override
        protected void writeString(String text, List<TextPosition> positions) throws IOException {
            TextPosition first = positions.getFirst();
            TextPosition last = positions.getLast();
            if (Math.abs(first.getYDirAdj() - line) < 2 && first.getXDirAdj() - end > Math.max(first.getWidthOfSpace() * 2.5f, 8)) {
                writeString("\t");
            }
            super.writeString(text, positions);
            end = last.getXDirAdj() + last.getWidthDirAdj();
            line = first.getYDirAdj();
        }
    }
}
