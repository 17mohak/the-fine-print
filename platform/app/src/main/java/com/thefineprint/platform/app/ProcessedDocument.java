package com.thefineprint.platform.app;

import com.thefineprint.platform.understand.Analysis;
import java.util.Optional;

/**
 * What the service knows about a document once it is ready.
 *
 * @param modelReview present only after the reader asked for one
 */
record ProcessedDocument(Analysis analysis, Optional<ModelReviewed> modelReview) {

    /** How much of the document an external model saw. */
    record ModelReviewed(String provider, int clausesSent, int clausesTotal, int suggested) {
    }
}
