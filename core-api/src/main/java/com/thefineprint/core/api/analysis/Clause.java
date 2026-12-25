package com.thefineprint.core.api.analysis;

import com.thefineprint.core.api.text.Span;
import java.util.List;

/**
 * A numbered or titled part of the document.
 *
 * @param id unique within the document
 * @param label the number as printed ("4.2"), or empty when the part only has a title
 * @param heading the title as printed, or empty
 * @param parentId the enclosing clause, or empty
 */
public record Clause(String id, String label, String heading, String parentId, Span span, int pageFrom, int pageTo,
        List<Block> blocks) {

    public Clause {
        blocks = List.copyOf(blocks);
    }

    /** "4.2 Waiting periods", or whichever part exists. */
    public String title() {
        return (label + " " + heading).strip();
    }
}
