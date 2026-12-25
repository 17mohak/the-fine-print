package com.thefineprint.platform.understand;

import com.thefineprint.core.api.analysis.ExtractedValue;
import com.thefineprint.core.api.analysis.FindingCategory;
import com.thefineprint.platform.provenance.EvidenceAnchor;
import java.util.List;

/**
 * Something worth the reader's attention, with a verified passage behind it.
 *
 * @param explanation our plain-language reading; never presented as the document's words
 * @param evidence the document's own words and their place; always verified
 * @param related other parts of the document, each with the reason it is related
 */
public record Finding(String id, Origin origin, String ruleId, FindingCategory category, String title,
        String explanation, EvidenceAnchor evidence, String clauseId, List<ExtractedValue> values,
        List<Related> related, List<String> checks, String limitation) {

    /** Who proposed the finding. Its quotation was verified in the same way whichever it was. */
    public enum Origin {
        /** A fixed, tested rule of a domain module. */
        RULE,
        /** An external language model, used with the reader's consent. */
        MODEL
    }

    /** Why another clause is listed as related. Only relations that the text itself shows. */
    public enum Basis {
        /** The clause with the evidence names the other one. */
        REFERS_TO,
        /** The other clause names the one with the evidence. */
        REFERRED_TO_BY,
        /** The other clause defines a term used in the evidence. */
        DEFINES_TERM
    }

    /**
     * @param because the reference or the term, as printed
     */
    public record Related(String clauseId, Basis basis, String because) {
    }

    public Finding {
        if (!evidence.verified()) {
            throw new IllegalArgumentException("a finding needs verified evidence");
        }
        values = List.copyOf(values);
        related = List.copyOf(related);
        checks = List.copyOf(checks);
    }
}
