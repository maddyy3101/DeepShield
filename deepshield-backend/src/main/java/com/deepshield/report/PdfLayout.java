package com.deepshield.report;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class PdfLayout implements AutoCloseable {
    private static final float LEADING = 1.35f;
    private static final float PARAGRAPH_SPACING = 6;
    private static final float MARGIN = 48;
    private static final float WIDTH = PageSize.A4.getWidth() - 2 * MARGIN;
    private static final Color ACCENT = new Color(25, 75, 101);
    private static final Color INK = new Color(27, 32, 36);
    private static final Color MUTED = new Color(70, 77, 83);
    private static final Color LINE = new Color(200, 207, 212);
    private static final Color SHADE = new Color(243, 246, 248);

    private final Document document = new Document(PageSize.A4, MARGIN, MARGIN, 58, 55);
    private final Fonts fonts;

    PdfLayout(Fonts fonts, OutputStream output, String shortId, String generatedAt, String subject) {
        this.fonts = fonts;
        try {
            var writer = PdfWriter.getInstance(document, output);
            writer.setPageEvent(new PageFurniture(shortId, generatedAt));
            document.addTitle("DeepShield Analysis Report " + shortId);
            document.addAuthor("DeepShield");
            document.addSubject(subject);
            document.addCreator("DeepShield");
            document.addCreationDate();
            document.open();
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not initialize PDF report", e);
        }
    }

    void title(String title) {
        paragraph(title, 26, fonts.bold(), ACCENT);
    }

    void text(String text) {
        paragraph(text, 10, fonts.regular(), INK);
    }

    void summary(String heading, String verdict, String warning, List<String> paragraphs) {
        var block = table(1);
        block.setKeepTogether(true);
        block.addCell(headingCell(heading, 1));
        var badge = cell(verdict, 11, fonts.bold(), Color.WHITE, ACCENT);
        badge.setHorizontalAlignment(Element.ALIGN_CENTER);
        block.addCell(badge);
        if (warning != null) {
            block.addCell(cell(warning, 10, fonts.bold(), new Color(126, 35, 28), new Color(255, 239, 234)));
        }
        paragraphs.forEach(text -> block.addCell(proseCell(text, 1)));
        add(block);
    }

    void sectionText(String heading, String... paragraphs) {
        var block = table(1);
        block.setKeepTogether(true);
        block.addCell(headingCell(heading, 1));
        for (String text : paragraphs) block.addCell(proseCell(text, 1));
        add(block);
    }

    private PdfPCell proseCell(String text, int columns) {
        var body = cell(text, 10, fonts.regular(), INK, Color.WHITE);
        body.setColspan(columns);
        body.setBorder(Rectangle.NO_BORDER);
        body.setPadding(0);
        body.setPaddingBottom(PARAGRAPH_SPACING);
        return body;
    }

    void data(String heading, String label, List<Row> rows) {
        data(heading, label, rows, null);
    }

    void data(String heading, String label, List<Row> rows, String note) {
        var table = table(2, note == null ? 1 : 1.7f, 2.65f);
        if (note == null) {
            headers(table, heading, label, "Value");
        } else {
            table.setKeepTogether(true);
            table.addCell(headingCell(heading, 2));
            table.addCell(proseCell(note, 2));
            table.addCell(cell(label, 10, fonts.bold(), INK, SHADE));
            table.addCell(cell("Value", 10, fonts.bold(), INK, SHADE));
        }
        for (int index = 0; index < rows.size(); index++) {
            Row row = rows.get(index);
            Color background = index % 2 == 0 ? Color.WHITE : SHADE;
            table.addCell(cell(row.label(), 10, fonts.regular(), INK, background));
            table.addCell(cell(row.value(), row.mono() ? 8 : 10, row.mono() ? fonts.mono() : fonts.regular(),
                    INK, background));
        }
        add(table);
    }

    void grid(String heading, String[] labels, float[] widths, List<String[]> rows) {
        var table = table(labels.length, widths);
        headers(table, heading, labels);
        for (int index = 0; index < rows.size(); index++) {
            Color background = index % 2 == 0 ? Color.WHITE : SHADE;
            for (String value : rows.get(index)) {
                table.addCell(cell(value, 10, fonts.regular(), INK, background));
            }
        }
        add(table);
    }

    void figures(String heading, String note, List<Figure> figures) {
        var grid = table(2);
        grid.setKeepTogether(true);
        grid.addCell(headingCell(heading, 2));
        grid.addCell(proseCell(note, 2));
        for (Figure figure : figures) {
            int columns = figure.original().isPresent() ? 2 : 1;
            var card = new PdfPTable(columns);
            card.setWidthPercentage(100);
            figure.original().ifPresent(image -> card.addCell(imageCell(Optional.of(image), "Original crop", columns)));
            card.addCell(imageCell(figure.overlay(), "Grad-CAM overlay", columns));
            var caption = cell(figure.caption(), 10, fonts.bold(), INK, SHADE);
            caption.setColspan(columns);
            caption.setHorizontalAlignment(Element.ALIGN_CENTER);
            card.addCell(caption);
            var tile = new PdfPCell();
            tile.setBorder(Rectangle.NO_BORDER);
            tile.setPadding(3);
            tile.addElement(card);
            grid.addCell(tile);
        }
        if (figures.size() % 2 != 0) {
            var empty = new PdfPCell();
            empty.setBorder(Rectangle.NO_BORDER);
            grid.addCell(empty);
        }
        add(grid);
    }

    record Figure(String caption, Optional<Image> original, Optional<Image> overlay) {}

    void newPage() {
        document.newPage();
    }

    @Override
    public void close() {
        document.close();
    }

    private PdfPCell imageCell(Optional<Image> image, String label, int columns) {
        var cell = cell(image.isPresent() ? label : "Image unavailable", 9, fonts.regular(),
                MUTED, image.isPresent() ? Color.WHITE : SHADE);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setMinimumHeight(118);
        if (image.isPresent()) {
            var crop = image.get();
            crop.scaleToFit((WIDTH / 2 - 6) / columns - 9, 96);
            crop.setAlignment(Element.ALIGN_CENTER);
            cell.addElement(crop);
            var caption = new Paragraph(label, new Font(fonts.regular(), 9, Font.NORMAL, MUTED));
            caption.setAlignment(Element.ALIGN_CENTER);
            caption.setLeading(9 * LEADING);
            cell.addElement(caption);
        } else {
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        }
        return cell;
    }

    private PdfPTable table(int columns, float... widths) {
        var table = widths.length == 0 ? new PdfPTable(columns) : new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.setSpacingBefore(8);
        table.setSpacingAfter(4);
        table.setSplitRows(false);
        return table;
    }

    private void headers(PdfPTable table, String heading, String... labels) {
        if (heading != null) table.addCell(headingCell(heading, labels.length));
        for (String label : labels) table.addCell(cell(label, 10, fonts.bold(), INK, SHADE));
        table.setHeaderRows(heading == null ? 1 : 2);
    }

    private PdfPCell headingCell(String heading, int columns) {
        var cell = cell(heading, 14, fonts.bold(), ACCENT, Color.WHITE);
        cell.setColspan(columns);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPaddingLeft(0);
        return cell;
    }

    private PdfPCell cell(String text, float size, BaseFont base, Color color, Color background) {
        var cell = new PdfPCell(phrase(text, size, base, color));
        cell.setLeading(size * LEADING, 0);
        cell.setPadding(4);
        cell.setPaddingBottom(5);
        cell.setBorderColor(LINE);
        cell.setBorderWidth(0.45f);
        cell.setBackgroundColor(background);
        return cell;
    }

    private void paragraph(String text, float size, BaseFont base, Color color) {
        var paragraph = new Paragraph(phrase(text, size, base, color));
        paragraph.setLeading(size * LEADING);
        paragraph.setSpacingAfter(PARAGRAPH_SPACING);
        paragraph.setKeepTogether(true);
        add(paragraph);
    }

    private Phrase phrase(String text, float size, BaseFont preferred, Color color) {
        var phrase = new Phrase();
        var run = new StringBuilder();
        BaseFont current = preferred;
        for (int offset = 0; offset < text.length();) {
            int character = text.codePointAt(offset);
            offset += Character.charCount(character);
            BaseFont font = character == ' ' && current.charExists(character) ? current
                    : fonts.forCharacter(preferred, character);
            if (font != current && !run.isEmpty()) {
                phrase.add(new Chunk(run.toString(), new Font(current, size, Font.NORMAL, color)));
                run.setLength(0);
            }
            current = font;
            run.appendCodePoint(current.charExists(character) || character == '\n' ? character : '?');
        }
        phrase.add(new Chunk(run.toString(), new Font(current, size, Font.NORMAL, color)));
        return phrase;
    }

    private void add(Element element) {
        try {
            document.add(element);
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not write PDF report", e);
        }
    }

    record Row(String label, String value, boolean mono) {
        Row(String label, String value) {
            this(label, value, false);
        }
    }

    record Fonts(BaseFont regular, BaseFont bold, BaseFont mono, BaseFont tamil, BaseFont devanagari) {
        static Fonts load() throws IOException, DocumentException {
            // Keep OpenPDF's text extraction intact for Latin and machine-readable identifiers.
            BaseFont regular = load("NotoSans-Regular");
            BaseFont bold = load("NotoSans-Bold");
            BaseFont mono = load("NotoSansMono-Regular");
            LayoutProcessor.enable();
            return new Fonts(regular, bold, mono, load("NotoSansTamil-Regular"), load("NotoSansDevanagari-Regular"));
        }

        private static BaseFont load(String name) throws IOException, DocumentException {
            String resource = "fonts/" + name + ".ttf";
            try (var input = PdfLayout.class.getClassLoader().getResourceAsStream(resource)) {
                if (input == null) throw new IOException("Missing PDF font " + name);
                return BaseFont.createFont(resource, BaseFont.IDENTITY_H, BaseFont.EMBEDDED,
                        true, input.readAllBytes(), null);
            }
        }

        BaseFont forCharacter(BaseFont preferred, int character) {
            if (character == '\n' || preferred.charExists(character)) return preferred;
            if (tamil.charExists(character)) return tamil;
            if (devanagari.charExists(character)) return devanagari;
            return regular;
        }
    }

    private final class PageFurniture extends PdfPageEventHelper {
        private final String id;
        private final String generatedAt;
        private static final float PAGE_LABEL_WIDTH = 100;
        private final List<PdfTemplate> pageLabels = new ArrayList<>();

        private PageFurniture(String id, String generatedAt) {
            this.id = id;
            this.generatedAt = generatedAt;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            var canvas = writer.getDirectContent();
            float left = document.left();
            float right = document.right();
            float top = document.top();
            line(canvas, left, right, top + 7);
            line(canvas, left, right, 46);
            label(canvas, "DEEPSHIELD", fonts.bold(), 12, ACCENT, Element.ALIGN_LEFT, left, top + 19);
            label(canvas, "Deepfake Analysis Report  /  " + id, fonts.regular(), 9, MUTED,
                    Element.ALIGN_RIGHT, right, top + 20);
            label(canvas, "Confidential: for authorised use only", fonts.regular(), 8, MUTED,
                    Element.ALIGN_LEFT, left, 32);
            label(canvas, generatedAt, fonts.regular(), 8, MUTED, Element.ALIGN_CENTER, (left + right) / 2, 32);
            var pageLabel = canvas.createTemplate(PAGE_LABEL_WIDTH, 12);
            pageLabels.add(pageLabel);
            canvas.addTemplate(pageLabel, right - PAGE_LABEL_WIDTH, 32);
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            for (int page = 0; page < pageLabels.size(); page++) {
                label(pageLabels.get(page), "Page " + (page + 1) + " of " + pageLabels.size(),
                        fonts.regular(), 8, MUTED, Element.ALIGN_RIGHT, PAGE_LABEL_WIDTH, 0);
            }
        }

        private void label(PdfContentByte canvas, String text, BaseFont base, float size, Color color,
                           int alignment, float x, float y) {
            ColumnText.showTextAligned(canvas, alignment, new Phrase(text, new Font(base, size, Font.NORMAL, color)),
                    x, y, 0);
        }

        private void line(PdfContentByte canvas, float left, float right, float y) {
            canvas.saveState();
            canvas.setColorStroke(LINE);
            canvas.setLineWidth(0.6f);
            canvas.moveTo(left, y);
            canvas.lineTo(right, y);
            canvas.stroke();
            canvas.restoreState();
        }
    }
}
