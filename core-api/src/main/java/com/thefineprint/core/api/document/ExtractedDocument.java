package com.thefineprint.core.api.document;

import java.util.List;

/** All pages of a document, in order. */
public record ExtractedDocument(List<ExtractedPage> pages) {

    public ExtractedDocument {
        pages = List.copyOf(pages);
    }
}
