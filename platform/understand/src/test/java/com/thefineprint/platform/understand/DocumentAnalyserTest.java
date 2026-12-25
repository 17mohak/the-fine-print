package com.thefineprint.platform.understand;

import static org.assertj.core.api.Assertions.assertThat;

import com.thefineprint.core.api.analysis.Block;
import com.thefineprint.core.api.analysis.Clause;
import com.thefineprint.core.api.analysis.DocumentView;
import com.thefineprint.core.api.analysis.DomainAnalysis;
import com.thefineprint.core.api.analysis.ExtractedValue;
import com.thefineprint.core.api.analysis.FindingCandidate;
import com.thefineprint.core.api.analysis.FindingCategory;
import com.thefineprint.core.api.spi.DomainAnalyser;
import com.thefineprint.core.api.text.Span;
import com.thefineprint.platform.provenance.EvidenceVerifier;
import com.thefineprint.platform.provenance.ExactQuoteVerifier;
import com.thefineprint.platform.understand.DocumentAnalyser.Proposal;
import com.thefineprint.platform.understand.Finding.Basis;
import com.thefineprint.platform.understand.Finding.Origin;
import com.thefineprint.platform.understand.Finding.Related;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class DocumentAnalyserTest {

    private static final String TEXT = """
            1. "Room Rent" means the charge for a room.

            2. Room Rent is paid up to Rs. 5,000 per day.

            3. If the limit in Clause 2 is exceeded, all bills are reduced. See Annexure B and Clause 9. Section 45 of the \
            Insurance Act, 1938 applies.

            4. The Policy Year begins on 1 April 2026. A new Policy Year begins after 12 months.""";

    /** A domain that proposes whatever the test tells it to. */
    private record Domain(double certainty, Function<DocumentView, List<FindingCandidate>> proposals)
            implements DomainAnalyser {
        @Override
        public String id() {
            return "test";
        }

        @Override
        public String displayName() {
            return "Test paper";
        }

        @Override
        public double recognise(DocumentView document) {
            return certainty;
        }

        @Override
        public DomainAnalysis analyse(DocumentView document) {
            return new DomainAnalysis(proposals.apply(document), List.of());
        }
    }

    private static Analysis analyse(double certainty, Function<DocumentView, List<FindingCandidate>> proposals) {
        return analyser(certainty, proposals).analyse(Paper.print(TEXT));
    }

    private static DocumentAnalyser analyser(double certainty,
            Function<DocumentView, List<FindingCandidate>> proposals) {
        return new DocumentAnalyser(List.of(new Domain(certainty, proposals)),
                new EvidenceVerifier(new ExactQuoteVerifier()));
    }

    private static Clause clause(DocumentView document, String label) {
        return document.clauses().stream().filter(c -> c.label().equals(label)).findFirst().orElseThrow();
    }

    private static FindingCandidate candidate(Clause clause, Span evidence, List<ExtractedValue> values) {
        return new FindingCandidate("r", FindingCategory.FINANCIAL_LIMIT, "Title", "Our reading.", evidence,
                clause.id(), values, List.of(), "");
    }

    @Test
    void aSupportedProposalBecomesAFindingWithTheRelationsTheTextShows() {
        Analysis analysis = analyse(1, d -> {
            Clause c = clause(d, "2");
            return List.of(candidate(c, c.blocks().getFirst().span(), List.of()));
        });
        Finding finding = analysis.findings().getFirst();
        assertThat(finding.evidence().quote()).isEqualTo("2. Room Rent is paid up to Rs. 5,000 per day.");
        String first = clause(analysis.document(), "1").id();
        String third = clause(analysis.document(), "3").id();
        assertThat(finding.related()).containsExactlyInAnyOrder(
                new Related(third, Basis.REFERRED_TO_BY, "Clause 2"),
                new Related(first, Basis.DEFINES_TERM, "Room Rent"));
    }

    @Test
    void refusesEvidenceThatIsMisplacedCutOrMisread() {
        Analysis analysis = analyse(1, d -> {
            Clause second = clause(d, "2");
            Clause third = clause(d, "3");
            Block block = second.blocks().getFirst();
            int amount = block.text().indexOf("Rs.");
            return List.of(
                    candidate(second, third.blocks().getFirst().span(), List.of()),
                    candidate(second, block.locate(0, amount + 6), List.of()),
                    candidate(second, block.span(), List.of(
                            new ExtractedValue("Limit", block.locate(amount, amount + 9), "Rs. 9,000"))));
        });
        assertThat(analysis.findings()).isEmpty();
        assertThat(analysis.refused()).isEqualTo(3);
    }

    @Test
    void doesNotInterpretADocumentItDoesNotRecognise() {
        Analysis analysis = analyse(0.3, d -> {
            throw new AssertionError("must not be asked");
        });
        assertThat(analysis.kind()).isEmpty();
        assertThat(analysis.findings()).isEmpty();
        assertThat(analysis.values()).isNotEmpty();
    }

    @Test
    void listsDefinitionsValuesAndReferencesAsPrinted() {
        Analysis analysis = analyse(0, d -> List.of());
        assertThat(analysis.definitions()).singleElement().satisfies(d -> {
            assertThat(d.term()).isEqualTo("Room Rent");
            assertThat(d.usedIn()).containsExactly(clause(analysis.document(), "2").id());
        });
        assertThat(analysis.values()).extracting(KeyValue::text)
                .containsExactly("Rs. 5,000", "1 April 2026", "12 months");
        assertThat(analysis.references()).extracting(Reference::text)
                .as("a section of an Act is not a part of this document")
                .containsExactly("Clause 2", "Annexure B", "Clause 9");
        assertThat(analysis.references()).extracting(Reference::resolved).containsExactly(true, false, false);
        assertThat(analysis.undefinedTerms()).containsExactly("Policy Year");
    }

    @Test
    void aModelsProposalNeedsWordsThatAreInTheClauseItNames() {
        DocumentAnalyser analyser = analyser(0, d -> List.of());
        Analysis analysis = analyser.analyse(Paper.print(TEXT));
        String second = clause(analysis.document(), "2").id();
        Analysis extended = analyser.withProposals(analysis, List.of(
                new Proposal(FindingCategory.FINANCIAL_LIMIT, "Real", "Reading.", "paid up to Rs. 5,000", second),
                new Proposal(FindingCategory.FINANCIAL_LIMIT, "Invented", "Reading.", "paid up to Rs. 9,000", second),
                new Proposal(FindingCategory.FINANCIAL_LIMIT, "Elsewhere", "Reading.", "all bills are reduced", second),
                new Proposal(FindingCategory.FINANCIAL_LIMIT, "Nowhere", "Reading.", "paid", "c99")));
        assertThat(extended.findings()).singleElement().satisfies(f -> {
            assertThat(f.title()).isEqualTo("Real");
            assertThat(f.origin()).isEqualTo(Origin.MODEL);
            assertThat(f.limitation()).contains("the explanation was not");
        });
        assertThat(extended.refused()).isEqualTo(3);
    }
}
