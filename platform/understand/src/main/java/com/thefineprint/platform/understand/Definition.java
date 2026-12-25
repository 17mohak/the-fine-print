package com.thefineprint.platform.understand;

import com.thefineprint.core.api.text.Span;
import java.util.List;

/**
 * A term the document defines.
 *
 * @param span the whole definition
 * @param usedIn clauses, other than the defining one, that use the term exactly as defined
 */
public record Definition(String term, Span span, String clauseId, List<String> usedIn) {

    public Definition {
        usedIn = List.copyOf(usedIn);
    }
}
