package com.thefineprint.platform.provenance;

import com.thefineprint.core.api.model.MatchClass;
import com.thefineprint.core.api.text.Span;
import com.thefineprint.platform.canonical.PageRegion;
import java.util.List;

/**
 * A passage and its exact place. The quotation is always copied from the document, never from whoever proposed it.
 *
 * @param span code-point range in the canonical text
 * @param matchClass how the passage was matched
 * @param regions rectangles that cover it on the page images
 * @param confidence lowest text-recognition confidence in the passage; 1 for a text layer
 */
public record EvidenceAnchor(String quote, Span span, MatchClass matchClass, int pageFrom, int pageTo,
        List<PageRegion> regions, float confidence) {

    public EvidenceAnchor {
        regions = List.copyOf(regions);
    }

    /** Only an exact, cleanly cut match on reliably read text may be shown as the document's own words. */
    public boolean verified() {
        return matchClass == MatchClass.EXACT_UNIQUE || matchClass == MatchClass.EXACT_MULTI_DECLARED;
    }
}
