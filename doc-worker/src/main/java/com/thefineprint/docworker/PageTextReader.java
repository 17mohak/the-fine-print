package com.thefineprint.docworker;

import java.io.IOException;
import java.text.Bidi;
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
        if (Bidi.requiresBidi(text.toCharArray(), 0, text.length())) {
            addRightToLeft(text, positions);
        } else {
            addWords(positions);
        }
    }

    /**
     * What PDFBox hands over as one string can be a whole line: printed spaces are part of it, and so are cells that
     * were drawn out of order. One glyph can also stand for a letter and the space after it.
     */
    private void addWords(List<TextPosition> positions) {
        StringBuilder word = new StringBuilder();
        List<TextPosition> glyphs = new ArrayList<>();
        TextPosition previous = null;
        for (TextPosition p : positions) {
            if (previous != null && p.getXDirAdj() < previous.getXDirAdj() - p.getFontSizeInPt()) {
                flush(word, glyphs);
                pendingBreak = Math.max(pendingBreak, 1);
            }
            for (int cp : p.getUnicode().codePoints().toArray()) {
                if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) {
                    flush(word, glyphs);
                } else {
                    word.appendCodePoint(cp);
                    if (glyphs.isEmpty() || glyphs.getLast() != p) {
                        glyphs.add(p);
                    }
                }
            }
            previous = p;
        }
        flush(word, glyphs);
    }

    private void flush(StringBuilder word, List<TextPosition> glyphs) {
        if (!word.isEmpty()) {
            add(word.toString(), glyphs);
        }
        word.setLength(0);
        glyphs.clear();
    }

    /** PDFBox has already put these into reading order, so its text is used and all words share the line's box. */
    private void addRightToLeft(String text, List<TextPosition> positions) {
        for (String word : text.strip().split("(?U)\\s+")) {
            add(word, positions);
        }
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
