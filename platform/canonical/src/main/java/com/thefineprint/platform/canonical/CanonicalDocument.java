package com.thefineprint.platform.canonical;

import com.thefineprint.core.api.document.ExtractedDocument;
import com.thefineprint.core.api.document.PageWord;
import com.thefineprint.core.api.text.Span;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * The normalised text of a document with its links back to the source. Offsets are Unicode code points.
 */
public final class CanonicalDocument {

    /** Version of the normalisation rules; positions are only meaningful together with it. */
    public static final String VERSION = "canon-1.0";

    /** Marks a character that the layout implies but no word contains, such as the space between two lines. */
    private static final int SYNTHETIC = -1;

    /** A word with the page it is printed on. */
    record Placed(int page, PageWord word) {
    }

    private final ExtractedDocument source;
    private final String text;
    private final int[] codePoints;
    private final int[] origin;
    private final List<Placed> words;
    private final List<TextLine> lines;
    private final List<PageRegion> runningLines;
    private final BitSet boundaries;

    CanonicalDocument(ExtractedDocument source, String text, int[] origin, List<Placed> words, List<TextLine> lines,
            List<PageRegion> runningLines) {
        this.source = source;
        this.text = text;
        this.codePoints = text.codePoints().toArray();
        if (codePoints.length != origin.length) {
            throw new IllegalStateException("every character needs an origin");
        }
        this.origin = origin;
        this.words = List.copyOf(words);
        this.lines = List.copyOf(lines);
        this.runningLines = List.copyOf(runningLines);
        this.boundaries = Characters.boundaries(text);
    }

    public ExtractedDocument source() {
        return source;
    }

    public String text() {
        return text;
    }

    public int length() {
        return codePoints.length;
    }

    public List<TextLine> lines() {
        return lines;
    }

    /** Repeated headers, footers and page numbers that were left out of the reading text. */
    public List<PageRegion> runningLines() {
        return runningLines;
    }

    public String slice(Span span) {
        return new String(codePoints, span.start(), span.end() - span.start());
    }

    /** Normalises a quotation with the same rules as the document, so that the two can be compared exactly. */
    public static String normaliseQuote(String quote) {
        return TextNormaliser.running(quote);
    }

    /**
     * Whether text may be cut at this position without splitting what a reader sees as one character, one word or one
     * number.
     */
    public boolean cleanCut(int position) {
        if (position <= 0 || position >= codePoints.length) {
            return true;
        }
        return boundaries.get(position) && !Characters.insideWord(codePoints, position);
    }

    /** First page touched by the span. */
    public int pageAt(int position) {
        for (int i = Math.min(position, origin.length - 1); i >= 0; i--) {
            if (origin[i] != SYNTHETIC) {
                return words.get(origin[i]).page();
            }
        }
        return 1;
    }

    /** Lowest recognition confidence of the words under the span; 1 when all come from a text layer. */
    public float confidence(Span span) {
        float lowest = 1f;
        for (int i = span.start(); i < span.end(); i++) {
            if (origin[i] != SYNTHETIC) {
                lowest = Math.min(lowest, words.get(origin[i]).word().confidence());
            }
        }
        return lowest;
    }

    /** The rectangles that cover the span: one per printed line, in reading order. Whole words are covered. */
    public List<PageRegion> regions(Span span) {
        List<PageRegion> regions = new ArrayList<>();
        int last = SYNTHETIC;
        for (int i = span.start(); i < span.end(); i++) {
            if (origin[i] == SYNTHETIC || origin[i] == last) {
                continue;
            }
            Placed placed = words.get(origin[i]);
            PageWord w = placed.word();
            PageRegion previous = regions.isEmpty() ? null : regions.getLast();
            if (previous != null && w.breakBefore() == 0 && previous.page() == placed.page()) {
                regions.set(regions.size() - 1, new PageRegion(previous.page(), Math.min(previous.x0(), w.x0()),
                        Math.min(previous.y0(), w.y0()), Math.max(previous.x1(), w.x1()),
                        Math.max(previous.y1(), w.y1())));
            } else {
                regions.add(new PageRegion(placed.page(), w.x0(), w.y0(), w.x1(), w.y1()));
            }
            last = origin[i];
        }
        return regions;
    }
}
