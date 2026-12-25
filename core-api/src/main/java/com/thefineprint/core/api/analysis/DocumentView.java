package com.thefineprint.core.api.analysis;

import java.util.List;
import java.util.Optional;

/** Read-only view of a structured document given to domain modules. */
public interface DocumentView {

    /** The canonical text. All spans are code-point ranges of this string. */
    String text();

    List<Clause> clauses();

    Optional<Clause> clause(String id);

    /** Headings of the enclosing clauses, outermost first, ending with the clause's own heading. */
    List<String> headingPath(String clauseId);
}
