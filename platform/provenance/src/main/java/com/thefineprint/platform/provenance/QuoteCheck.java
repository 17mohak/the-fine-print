package com.thefineprint.platform.provenance;

import java.util.List;

/**
 * The answer to "is this in the document?".
 *
 * @param places every clean, exact occurrence, in document order
 * @param nearMiss the document's own wording when it differs only in capitals, quotation marks or dashes; else empty
 */
public record QuoteCheck(Outcome outcome, List<EvidenceAnchor> places, List<EvidenceAnchor> nearMiss) {

    /** What was established. */
    public enum Outcome {
        /** Word for word in the document, in one place. */
        FOUND_ONCE,
        /** Word for word in the document, in several places. */
        FOUND_SEVERAL,
        /** Present, but the text was recognised from an image with low confidence. */
        FOUND_UNCERTAIN_READING,
        /** The letters occur, but only by cutting a word, a number or a character in two. */
        CUTS_A_WORD,
        /** Not in the document as quoted, but something very similar is. */
        DIFFERS,
        /** Not in the document text that could be read. */
        NOT_FOUND
    }

    public QuoteCheck {
        places = List.copyOf(places);
        nearMiss = List.copyOf(nearMiss);
    }
}
