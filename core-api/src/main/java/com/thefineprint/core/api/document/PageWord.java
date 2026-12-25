package com.thefineprint.core.api.document;

/**
 * One word exactly as the worker reported it. Coordinates are PDF points from the top-left corner of the displayed page.
 *
 * @param breakBefore 0 = same line as the previous word, 1 = new line, 2 = new paragraph as judged by the reader
 * @param confidence 0..1; 1 for a text layer
 */
public record PageWord(String text, float x0, float y0, float x1, float y1, int breakBefore, float size,
        boolean bold, float confidence) {
}
