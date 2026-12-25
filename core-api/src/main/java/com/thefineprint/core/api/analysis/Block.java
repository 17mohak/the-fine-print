package com.thefineprint.core.api.analysis;

import com.thefineprint.core.api.text.Span;

/**
 * One paragraph, heading or list item of the canonical text.
 *
 * @param span its place in the canonical text, in code points
 * @param text the exact text of that span
 * @param clauseId the clause it belongs to
 */
public record Block(int id, Span span, String text, Kind kind, String clauseId, int page) {

    /** What the block is in the layout. */
    public enum Kind {
        HEADING,
        PARAGRAPH,
        /** A line of a table of contents: never treated as a provision. */
        CONTENTS
    }

    /** The document position of a part of {@link #text}, given as ordinary Java string indexes. */
    public Span locate(int from, int to) {
        int start = span.start() + text.codePointCount(0, from);
        return new Span(start, start + text.codePointCount(from, to));
    }
}
