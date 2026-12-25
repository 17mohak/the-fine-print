package com.thefineprint.docworker;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDFontDescriptor;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/** Reads the text layer of one page at a time as positioned words, in the order the document presents them. */
final class PageTextReader extends PDFTextStripper {

    private final int maxCharacters;
    private int characters;
    private boolean overLimit;
    private int pendingBreak;
    private List<Word> words = new ArrayList<>();

    PageTextReader(int maxCharacters) {
        this.maxCharacters = maxCharacters;
        setSuppressDuplicateOverlappingText(true); // text drawn twice to look bold is one piece of text
    }

    List<Word> read(PDDocument document, int pageNumber) throws IOException, WorkerFailure {
        words = new ArrayList<>();
        pendingBreak = 2;
        setStartPage(pageNumber);
        setEndPage(pageNumber);
        getText(document);
        if (overLimit) {
            throw new WorkerFailure(WorkerFailure.Code.TOO_MUCH_TEXT);
        }
        return words;
    }

    @Override
    protected void writeString(String text, List<TextPosition> positions) {
        if (overLimit || text.isBlank() || positions.isEmpty()) {
            return;
        }
        characters += text.length();
        if (characters > maxCharacters) {
            overLimit = true;
            return;
        }
        // The reader treats a printed space as part of the word, so one "word" can be a whole line.
        List<List<TextPosition>> groups = splitAtSpaces(positions);
        String[] parts = text.strip().split("(?U)\\s+");
        if (parts.length != groups.size()) {
            add(text.strip(), positions);
            return;
        }
        for (int i = 0; i < parts.length; i++) {
            add(parts[i], groups.get(i));
        }
    }

    private static List<List<TextPosition>> splitAtSpaces(List<TextPosition> positions) {
        List<List<TextPosition>> groups = new ArrayList<>();
        List<TextPosition> current = new ArrayList<>();
        for (TextPosition p : positions) {
            if (!p.getUnicode().isBlank()) {
                current.add(p);
            } else if (!current.isEmpty()) {
                groups.add(current);
                current = new ArrayList<>();
            }
        }
        if (!current.isEmpty()) {
            groups.add(current);
        }
        return groups;
    }

    private void add(String text, List<TextPosition> positions) {
        float x0 = Float.MAX_VALUE;
        float y0 = Float.MAX_VALUE;
        float x1 = 0;
        float y1 = 0;
        for (TextPosition p : positions) {
            float height = Math.max(p.getHeightDir(), p.getFontSizeInPt() * 0.7f);
            x0 = Math.min(x0, p.getXDirAdj());
            y0 = Math.min(y0, p.getYDirAdj() - height);
            x1 = Math.max(x1, p.getXDirAdj() + p.getWidthDirAdj());
            y1 = Math.max(y1, p.getYDirAdj() + p.getFontSizeInPt() * 0.2f);
        }
        TextPosition first = positions.getFirst();
        words.add(new Word(text, x0, y0, x1, y1, pendingBreak, first.getFontSizeInPt(), isBold(first.getFont()), 1f));
        pendingBreak = 0;
    }

    @Override
    protected void writeWordSeparator() {
        // The separator is implied by the next word.
    }

    @Override
    protected void writeLineSeparator() {
        pendingBreak = Math.max(pendingBreak, 1);
    }

    @Override
    protected void writeParagraphSeparator() {
        pendingBreak = 2;
    }

    private static boolean isBold(PDFont font) {
        String name = font.getName();
        if (name != null) {
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.contains("bold") || lower.contains("black") || lower.contains("heavy")) {
                return true;
            }
        }
        PDFontDescriptor descriptor = font.getFontDescriptor();
        return descriptor != null && (descriptor.isForceBold() || descriptor.getFontWeight() >= 600);
    }
}
