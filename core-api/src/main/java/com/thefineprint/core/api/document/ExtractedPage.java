package com.thefineprint.core.api.document;

import java.util.List;

/**
 * One page as the worker reported it.
 *
 * @param number 1-based page number
 * @param hasImages whether the page draws raster images; with no words, that usually means a scan
 */
public record ExtractedPage(int number, float width, float height, TextSource source, boolean hasImages,
        List<PageWord> words) {

    public ExtractedPage {
        words = List.copyOf(words);
    }

    /** True when the page shows something that could not be read, as opposed to being blank. */
    public boolean unread() {
        return source == TextSource.NONE && hasImages;
    }
}
