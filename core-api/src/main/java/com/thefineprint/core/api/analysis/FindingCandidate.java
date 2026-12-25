package com.thefineprint.core.api.analysis;

import com.thefineprint.core.api.text.Span;
import java.util.List;

/**
 * Something a domain module or a model proposes to tell the reader. Nothing here is trusted until the quotation has been
 * checked against the document.
 *
 * @param ruleId stable identifier of what proposed it
 * @param explanation what a provision of this kind generally does, in plain words; an interpretation, not a quotation
 * @param evidence the passage it rests on
 * @param clauseId the clause that contains the passage
 * @param checks practical things the reader may want to look into
 * @param limitation what this finding does not establish; may be empty
 */
public record FindingCandidate(String ruleId, FindingCategory category, String title, String explanation,
        Span evidence, String clauseId, List<ExtractedValue> values, List<String> checks, String limitation) {

    public FindingCandidate {
        values = List.copyOf(values);
        checks = List.copyOf(checks);
    }
}
