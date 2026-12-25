package com.thefineprint.platform.understand;

import com.thefineprint.core.api.text.Span;

/**
 * A place where the document points to another part of itself or to another paper.
 *
 * @param text the reference as printed, for example "Clause 6.1"
 * @param fromClauseId where it is printed
 * @param targetClauseId the clause it names; empty when that part was not found in this document
 */
public record Reference(String text, Span span, String fromClauseId, String targetClauseId) {

    public boolean resolved() {
        return !targetClauseId.isEmpty();
    }
}
