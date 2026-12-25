package com.thefineprint.platform.app;

import com.thefineprint.core.api.analysis.Block;
import com.thefineprint.core.api.analysis.Clause;
import com.thefineprint.core.api.analysis.MissingTopic;
import com.thefineprint.core.api.document.ExtractedPage;
import com.thefineprint.core.api.document.TextSource;
import com.thefineprint.core.api.text.Span;
import com.thefineprint.platform.app.ApiException.Problem;
import com.thefineprint.platform.canonical.CanonicalDocument;
import com.thefineprint.platform.canonical.PageRegion;
import com.thefineprint.platform.documents.StoredDocument;
import com.thefineprint.platform.documents.StoredDocument.Stage;
import com.thefineprint.platform.provenance.EvidenceAnchor;
import com.thefineprint.platform.provenance.QuoteCheck;
import com.thefineprint.platform.understand.Analysis;
import com.thefineprint.platform.understand.Finding;
import com.thefineprint.platform.understand.StructuredDocument;
import java.time.Instant;
import java.util.List;

/** The JSON the browser receives, described in {@code api/openapi.yaml}. */
final class Views {

    private static final int CONTEXT = 70;

    private Views() {
    }

    record Workspace(Limits limits, boolean readsScans, String modelProvider, String hostedBy,
            Instant expiresAt,
            List<Status> documents) {
    }

    record Limits(long maxFileBytes, int maxPages, int maxDocuments, long idleMinutes, long maximumMinutes) {
    }

    record Status(String id, String fileName, int size, String sha256, Instant receivedAt, Stage stage,
            Failure failure) {

        static Status of(StoredDocument<?> d) {
            Failure failure = null;
            if (d.stage() == Stage.FAILED) {
                Problem problem = Problem.of(d.failure());
                failure = new Failure(problem.name(), problem.title(), problem.detail());
            }
            return new Status(d.id(), d.fileName(), d.size(), d.fingerprint(), d.receivedAt(), d.stage(), failure);
        }
    }

    record Failure(String code, String title, String detail) {
    }

    record Content(String title, int characters, String textVersion, List<Page> pages, List<Part> clauses) {

        static Content of(Analysis analysis) {
            StructuredDocument d = analysis.document();
            return new Content(d.title(), d.canonical().length(), CanonicalDocument.VERSION,
                    d.canonical().source().pages().stream().map(Page::of).toList(),
                    d.clauses().stream().map(Part::of).toList());
        }
    }

    record Page(int number, float width, float height, TextSource source, boolean unread) {

        static Page of(ExtractedPage p) {
            return new Page(p.number(), p.width(), p.height(), p.source(), p.unread());
        }
    }

    record Part(String id, String label, String heading, String parentId, int pageFrom, int pageTo,
            List<Paragraph> blocks) {

        static Part of(Clause c) {
            return new Part(c.id(), c.label(), c.heading(), c.parentId(), c.pageFrom(), c.pageTo(),
                    c.blocks().stream().map(b -> new Paragraph(b.id(), b.span().start(), b.span().end(), b.kind(),
                            b.page(), b.text())).toList());
        }
    }

    record Paragraph(int id, int start, int end, Block.Kind kind, int page, String text) {
    }

    /** A passage of the document and its place. Offsets count Unicode code points of the text. */
    record Passage(String quote, int start, int end, int pageFrom, int pageTo, String clauseId, String clauseTitle,
            List<PageRegion> regions, boolean verified, boolean recognisedFromImage) {

        static Passage of(StructuredDocument document, EvidenceAnchor a) {
            Clause clause = clauseAt(document, a.span().start());
            boolean image = document.canonical().source().pages().stream()
                    .anyMatch(p -> p.number() >= a.pageFrom() && p.number() <= a.pageTo()
                            && p.source() == TextSource.OCR);
            return new Passage(a.quote(), a.span().start(), a.span().end(), a.pageFrom(), a.pageTo(),
                    clause == null ? "" : clause.id(), clause == null ? "" : title(document, clause), a.regions(),
                    a.verified(), image);
        }
    }

    record Report(Kind kind, List<FindingView> findings, List<MissingTopic> missing, List<ReferenceView> notFound,
            List<String> undefinedTerms, List<DefinitionView> definitions, List<ValueView> values,
            List<Integer> unreadPages, List<Integer> pagesReadFromImages, int refused, ModelUse model) {

        static Report of(ProcessedDocument processed) {
            Analysis a = processed.analysis();
            StructuredDocument d = a.document();
            return new Report(a.kind().map(k -> new Kind(k.id(), k.name())).orElse(null),
                    a.findings().stream().map(f -> FindingView.of(d, f)).toList(), a.missing(),
                    a.references().stream().filter(r -> !r.resolved())
                            .map(r -> new ReferenceView(r.text(), r.fromClauseId(), titleOf(d, r.fromClauseId()),
                                    d.canonical().pageAt(r.span().start()))).distinct().toList(),
                    a.undefinedTerms(),
                    a.definitions().stream().map(x -> new DefinitionView(x.term(), x.clauseId(),
                            d.canonical().pageAt(x.span().start()), x.usedIn().size())).toList(),
                    a.values().stream().map(v -> new ValueView(v.kind().name(), v.text(), v.span().start(),
                            v.span().end(), v.clauseId(), titleOf(d, v.clauseId()),
                            d.canonical().pageAt(v.span().start()))).toList(),
                    a.unreadPages(),
                    d.canonical().source().pages().stream().filter(p -> p.source() == TextSource.OCR)
                            .map(ExtractedPage::number).toList(),
                    a.refused(), processed.modelReview().map(m -> new ModelUse(m.provider(), m.clausesSent(),
                            m.clausesTotal(), m.suggested())).orElse(null));
        }
    }

    record Kind(String id, String name) {
    }

    record ModelUse(String provider, int clausesSent, int clausesTotal, int suggested) {
    }

    record Labelled(String id, String title) {
    }

    record FindingView(String id, Finding.Origin origin, Labelled category, String title, String explanation,
            Passage evidence, List<Value> values, List<RelatedView> related, List<String> checks,
            String limitation) {

        static FindingView of(StructuredDocument d, Finding f) {
            return new FindingView(f.id(), f.origin(), new Labelled(f.category().name(), f.category().title()),
                    f.title(), f.explanation(), Passage.of(d, f.evidence()),
                    f.values().stream().map(v -> new Value(v.label(), v.text(), v.span().start(), v.span().end()))
                            .toList(),
                    f.related().stream().map(r -> new RelatedView(r.clauseId(), titleOf(d, r.clauseId()),
                            d.clause(r.clauseId()).orElseThrow().pageFrom(), r.basis(), r.because())).toList(),
                    f.checks(), f.limitation());
        }
    }

    record Value(String label, String text, int start, int end) {
    }

    record RelatedView(String clauseId, String title, int page, Finding.Basis basis, String because) {
    }

    record ReferenceView(String text, String clauseId, String clauseTitle, int page) {
    }

    record DefinitionView(String term, String clauseId, int page, int usedInClauses) {
    }

    record ValueView(String kind, String text, int start, int end, String clauseId, String clauseTitle, int page) {
    }

    record SearchResult(List<Hit> hits, boolean more) {
    }

    record Hit(String before, String match, String after, Passage place) {

        static Hit of(StructuredDocument d, EvidenceAnchor a) {
            CanonicalDocument c = d.canonical();
            Clause clause = clauseAt(d, a.span().start());
            int lowest = clause == null ? 0 : clause.span().start();
            int highest = clause == null ? c.length() : clause.span().end();
            int from = Math.max(lowest, a.span().start() - CONTEXT);
            while (from > lowest && !c.cleanCut(from)) {
                from--;
            }
            int to = Math.min(highest, a.span().end() + CONTEXT);
            while (to < highest && !c.cleanCut(to)) {
                to++;
            }
            return new Hit((from > lowest ? "…" : "") + c.slice(new Span(from, a.span().start())), a.quote(),
                    c.slice(new Span(a.span().end(), Math.max(to, a.span().end()))) + (to < highest ? "…" : ""),
                    Passage.of(d, a));
        }
    }

    record QuoteAnswer(QuoteCheck.Outcome outcome, List<Passage> places, List<Passage> similar,
            List<Integer> unreadPages) {
    }

    private static Clause clauseAt(StructuredDocument document, int position) {
        return document.clauses().stream()
                .filter(c -> c.span().start() <= position && position < c.span().end()).findFirst().orElse(null);
    }

    private static String titleOf(StructuredDocument document, String clauseId) {
        return document.clause(clauseId).map(c -> title(document, c)).orElse("");
    }

    /** The clause's own title, or its number with the heading it stands under: "2.5 Definitions". */
    private static String title(StructuredDocument document, Clause clause) {
        if (!clause.heading().isEmpty()) {
            return clause.title();
        }
        for (Clause above = clause; above != null; above = document.clause(above.parentId()).orElse(null)) {
            if (!above.heading().isEmpty()) {
                return clause.label() + " " + above.heading();
            }
        }
        return clause.label().isEmpty() ? "Opening text" : clause.label();
    }
}
