package com.thefineprint.platform.understand;

import com.thefineprint.core.api.analysis.MissingTopic;
import java.util.List;
import java.util.Optional;

/**
 * Everything established about one document.
 *
 * @param kind the recognised kind of document; empty when none was, in which case there are no findings
 * @param undefinedTerms phrases printed like defined terms for which no definition was found
 * @param refused proposals dropped because their quotation could not be verified
 */
public record Analysis(StructuredDocument document, Optional<Kind> kind, List<Finding> findings,
        List<MissingTopic> missing, List<Definition> definitions, List<Reference> references, List<KeyValue> values,
        List<String> undefinedTerms, int refused) {

    /** A kind of document that a domain module can interpret. */
    public record Kind(String id, String name) {
    }

    public Analysis {
        findings = List.copyOf(findings);
        missing = List.copyOf(missing);
        definitions = List.copyOf(definitions);
        references = List.copyOf(references);
        values = List.copyOf(values);
        undefinedTerms = List.copyOf(undefinedTerms);
    }

    /** Pages that show something which could not be read. Nothing can be said about them. */
    public List<Integer> unreadPages() {
        return document.canonical().source().pages().stream().filter(p -> p.unread()).map(p -> p.number()).toList();
    }
}
