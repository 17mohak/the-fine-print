package com.thefineprint.core.api.document;

/** Where a page's words came from. */
public enum TextSource {
    /** The text stored in the PDF itself. */
    TEXT_LAYER,
    /** Recognised from a page image; may contain reading errors. */
    OCR,
    /** No words could be read. */
    NONE
}
