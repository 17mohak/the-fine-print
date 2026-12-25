package com.thefineprint.platform.provenance;

import com.thefineprint.core.api.model.MatchClass;
import com.thefineprint.core.api.spi.QuoteVerifier;
import com.thefineprint.core.api.text.Span;
import com.thefineprint.platform.canonical.CanonicalDocument;
import com.thefineprint.platform.provenance.QuoteCheck.Outcome;
import java.util.List;
import java.util.Optional;

/**
 * The gate every finding passes, whoever proposed it. Exact matching only: a similar passage is reported as similar and
 * never upgraded to a verified quotation.
 */
public final class EvidenceVerifier {

    /** Below this, a word recognised from a page image is too uncertain to quote as fact. */
    static final float MINIMUM_CONFIDENCE = 0.6f;

    private final QuoteVerifier verifier;

    public EvidenceVerifier(QuoteVerifier verifier) {
        this.verifier = verifier;
    }

    /**
     * Verifies a quotation that claims to come from one part of the document.
     *
     * @param scope the clause it is said to be in, or empty for the whole document
     * @return an anchor, verified or carrying the reason it is not; empty when the words are not there at all
     */
    public Optional<EvidenceAnchor> verify(CanonicalDocument document, String quote, Optional<Span> scope) {
        String normalised = CanonicalDocument.normaliseQuote(quote);
        if (normalised.isEmpty()) {
            return Optional.empty();
        }
        List<Span> inScope = verifier.find(document.text(), normalised).stream()
                .filter(s -> scope.map(limit -> contains(limit, s)).orElse(true)).toList();
        if (inScope.isEmpty()) {
            return Optional.empty();
        }
        List<Span> clean = inScope.stream().filter(s -> clean(document, s)).toList();
        if (clean.isEmpty()) {
            return Optional.of(anchor(document, inScope.getFirst(), MatchClass.MISALIGNED));
        }
        return Optional.of(anchor(document, clean.getFirst(),
                clean.size() == 1 ? MatchClass.EXACT_UNIQUE : MatchClass.AMBIGUOUS));
    }

    /** Verifies a passage whose exact position is already claimed, by reading the document at that position. */
    public EvidenceAnchor verifyAt(CanonicalDocument document, Span span) {
        if (span.end() > document.length() || span.start() == span.end()) {
            throw new IllegalArgumentException("the passage is outside the document");
        }
        return anchor(document, span, clean(document, span) ? MatchClass.EXACT_UNIQUE : MatchClass.MISALIGNED);
    }

    /** Checks words a person typed or pasted, and explains the result. */
    public QuoteCheck check(CanonicalDocument document, String quote) {
        String normalised = CanonicalDocument.normaliseQuote(quote);
        if (normalised.isEmpty()) {
            throw new IllegalArgumentException("a quotation must not be empty");
        }
        List<Span> found = verifier.find(document.text(), normalised);
        List<EvidenceAnchor> places = found.stream().filter(s -> clean(document, s))
                .map(s -> anchor(document, s, found.size() == 1 ? MatchClass.EXACT_UNIQUE
                        : MatchClass.EXACT_MULTI_DECLARED)).toList();
        if (!places.isEmpty()) {
            boolean uncertain = places.stream().noneMatch(EvidenceAnchor::verified);
            return new QuoteCheck(uncertain ? Outcome.FOUND_UNCERTAIN_READING
                    : places.size() == 1 ? Outcome.FOUND_ONCE : Outcome.FOUND_SEVERAL, places, List.of());
        }
        if (!found.isEmpty()) {
            return new QuoteCheck(Outcome.CUTS_A_WORD, List.of(), List.of());
        }
        List<EvidenceAnchor> similar = verifier.find(fold(document.text()), fold(normalised)).stream()
                .filter(s -> clean(document, s))
                .map(s -> anchor(document, s, MatchClass.FUZZY_UNVERIFIED)).toList();
        return new QuoteCheck(similar.isEmpty() ? Outcome.NOT_FOUND : Outcome.DIFFERS, List.of(), similar);
    }

    /** Every place the words occur, ignoring capitals and the style of quotation marks and dashes. For searching. */
    public List<EvidenceAnchor> search(CanonicalDocument document, String words, int limit) {
        String query = fold(CanonicalDocument.normaliseQuote(words));
        if (query.isEmpty()) {
            return List.of();
        }
        return verifier.find(fold(document.text()), query).stream().limit(limit)
                .map(s -> anchor(document, s, MatchClass.FUZZY_UNVERIFIED)).toList();
    }

    private static boolean clean(CanonicalDocument document, Span span) {
        return document.cleanCut(span.start()) && document.cleanCut(span.end());
    }

    private static boolean contains(Span outer, Span inner) {
        return outer.start() <= inner.start() && inner.end() <= outer.end();
    }

    private static EvidenceAnchor anchor(CanonicalDocument document, Span span, MatchClass match) {
        float confidence = document.confidence(span);
        boolean exact = match == MatchClass.EXACT_UNIQUE || match == MatchClass.EXACT_MULTI_DECLARED;
        return new EvidenceAnchor(document.slice(span), span,
                exact && confidence < MINIMUM_CONFIDENCE ? MatchClass.LOW_CONFIDENCE : match,
                document.pageAt(span.start()), document.pageAt(span.end() - 1), document.regions(span), confidence);
    }

    /** Folds one code point to one code point, so positions in the folded text are positions in the original. */
    private static String fold(String text) {
        StringBuilder out = new StringBuilder(text.length());
        text.codePoints().forEach(cp -> out.appendCodePoint(switch (cp) {
            case '\u2018', '\u2019', '\u201B' -> '\'';
            case '\u201C', '\u201D', '\u201E' -> '"';
            case '\u2010', '\u2011', '\u2012', '\u2013', '\u2014' -> '-';
            case '\n' -> ' ';
            default -> Character.toLowerCase(cp);
        }));
        return out.toString();
    }
}
