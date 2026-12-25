package com.thefineprint.platform.understand;

import com.thefineprint.core.api.analysis.Clause;
import com.thefineprint.core.api.analysis.DomainAnalysis;
import com.thefineprint.core.api.analysis.ExtractedValue;
import com.thefineprint.core.api.analysis.FindingCandidate;
import com.thefineprint.core.api.analysis.FindingCategory;
import com.thefineprint.core.api.spi.DomainAnalyser;
import com.thefineprint.core.api.text.Span;
import com.thefineprint.platform.canonical.CanonicalDocument;
import com.thefineprint.platform.provenance.EvidenceAnchor;
import com.thefineprint.platform.provenance.EvidenceVerifier;
import com.thefineprint.platform.understand.Finding.Basis;
import com.thefineprint.platform.understand.Finding.Origin;
import com.thefineprint.platform.understand.Finding.Related;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Runs the domain modules and lets through only what the document itself supports. */
public final class DocumentAnalyser {

    /** Below this a document is not treated as belonging to a domain, and no findings are made. */
    static final double RECOGNISED = 0.5;
    private static final int MAX_RELATED = 6;

    /** A proposal from outside the rules: a claim, the words it says support it, and where they should be. */
    public record Proposal(FindingCategory category, String title, String explanation, String quote, String clauseId) {
    }

    private final List<DomainAnalyser> domains;
    private final EvidenceVerifier verifier;

    public DocumentAnalyser(List<DomainAnalyser> domains, EvidenceVerifier verifier) {
        this.domains = List.copyOf(domains);
        this.verifier = verifier;
    }

    public Analysis analyse(CanonicalDocument canonical) {
        StructuredDocument document = Segmenter.segment(canonical);
        List<Definition> definitions = TextFacts.definitions(document);
        List<Reference> references = TextFacts.references(document);
        Optional<DomainAnalyser> domain = domains.stream()
                .max(Comparator.comparingDouble(d -> d.recognise(document)))
                .filter(d -> d.recognise(document) >= RECOGNISED);
        DomainAnalysis proposed = domain.map(d -> d.analyse(document))
                .orElse(new DomainAnalysis(List.of(), List.of()));

        List<Finding> findings = new ArrayList<>();
        int refused = 0;
        List<FindingCandidate> ordered = proposed.candidates().stream()
                .sorted(Comparator.comparing(FindingCandidate::category)
                        .thenComparing(c -> c.evidence().start())).toList();
        for (FindingCandidate c : ordered) {
            Optional<EvidenceAnchor> evidence = verified(document, c);
            if (evidence.isEmpty()) {
                refused++;
                continue;
            }
            findings.add(new Finding("f" + (findings.size() + 1), Origin.RULE, c.ruleId(), c.category(), c.title(),
                    c.explanation(), evidence.get(), c.clauseId(), c.values(),
                    related(document, definitions, references, c.clauseId(), evidence.get()), c.checks(),
                    c.limitation()));
        }
        return new Analysis(document, domain.map(d -> new Analysis.Kind(d.id(), d.displayName())), findings,
                proposed.missing(), definitions, references, TextFacts.values(document),
                TextFacts.undefinedTerms(document, definitions), refused);
    }

    /**
     * Adds proposals made by a language model. The model's quotation must be found word for word, once, in the clause
     * it names; everything else about the proposal stays marked as the model's reading.
     */
    public Analysis withProposals(Analysis analysis, List<Proposal> proposals) {
        List<Finding> findings = new ArrayList<>(analysis.findings().stream()
                .filter(f -> f.origin() != Origin.MODEL).toList());
        int refused = analysis.refused();
        StructuredDocument document = analysis.document();
        int number = 0;
        for (Proposal p : proposals) {
            Optional<Clause> clause = document.clause(p.clauseId());
            Optional<EvidenceAnchor> evidence = clause.flatMap(
                    c -> verifier.verify(document.canonical(), p.quote(), Optional.of(c.span())))
                    .filter(EvidenceAnchor::verified);
            if (evidence.isEmpty()) {
                refused++;
                continue;
            }
            findings.add(new Finding("m" + ++number, Origin.MODEL, "model", p.category(), p.title(), p.explanation(),
                    evidence.get(), p.clauseId(), List.of(),
                    related(document, analysis.definitions(), analysis.references(), p.clauseId(), evidence.get()),
                    List.of(), "Suggested by a language model. The quotation was checked; the explanation was not."));
        }
        return new Analysis(document, analysis.kind(), findings, analysis.missing(), analysis.definitions(),
                analysis.references(), analysis.values(), analysis.undefinedTerms(), refused);
    }

    private Optional<EvidenceAnchor> verified(StructuredDocument document, FindingCandidate candidate) {
        Span span = candidate.evidence();
        Optional<Clause> clause = document.clause(candidate.clauseId());
        boolean inside = clause.isPresent() && clause.get().span().start() <= span.start()
                && span.end() <= clause.get().span().end() && span.start() < span.end();
        if (!inside) {
            return Optional.empty();
        }
        for (ExtractedValue value : candidate.values()) {
            if (value.span().end() > document.canonical().length()
                    || !document.canonical().slice(value.span()).equals(value.text())) {
                return Optional.empty(); // a value must be readable at the place it claims to come from
            }
        }
        return Optional.of(verifier.verifyAt(document.canonical(), span)).filter(EvidenceAnchor::verified);
    }

    private static List<Related> related(StructuredDocument document, List<Definition> definitions,
            List<Reference> references, String clauseId, EvidenceAnchor evidence) {
        Map<String, Related> found = new LinkedHashMap<>();
        for (Reference r : references) {
            if (r.resolved() && r.fromClauseId().equals(clauseId)) {
                found.putIfAbsent(r.targetClauseId(), new Related(r.targetClauseId(), Basis.REFERS_TO, r.text()));
            }
        }
        for (Reference r : references) {
            if (r.targetClauseId().equals(clauseId)) {
                found.putIfAbsent(r.fromClauseId(), new Related(r.fromClauseId(), Basis.REFERRED_TO_BY, r.text()));
            }
        }
        for (Definition d : definitions) {
            if (!d.clauseId().equals(clauseId) && TextFacts.wholeWord(d.term()).matcher(evidence.quote()).find()) {
                found.putIfAbsent(d.clauseId(), new Related(d.clauseId(), Basis.DEFINES_TERM, d.term()));
            }
        }
        return found.values().stream().filter(r -> document.clause(r.clauseId()).isPresent())
                .limit(MAX_RELATED).toList();
    }
}
