package com.thefineprint.platform.provenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.thefineprint.core.api.document.ExtractedDocument;
import com.thefineprint.core.api.document.ExtractedPage;
import com.thefineprint.core.api.document.PageWord;
import com.thefineprint.core.api.document.TextSource;
import com.thefineprint.core.api.model.MatchClass;
import com.thefineprint.core.api.text.Span;
import com.thefineprint.platform.canonical.CanonicalDocument;
import com.thefineprint.platform.canonical.Canonicaliser;
import com.thefineprint.platform.provenance.QuoteCheck.Outcome;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EvidenceVerifierTest {

    private final EvidenceVerifier verifier = new EvidenceVerifier(new ExactQuoteVerifier());

    /** One page; every word gets the given recognition confidence. */
    private static CanonicalDocument document(String text, float confidence) {
        List<PageWord> words = new ArrayList<>();
        float x = 40;
        for (String word : text.split(" ")) {
            words.add(new PageWord(word, x, 50, x + 20, 60, words.isEmpty() ? 1 : 0, 10, false, confidence));
            x += 25;
        }
        return Canonicaliser.canonicalise(new ExtractedDocument(List.of(new ExtractedPage(1, 595, 842,
                confidence < 1 ? TextSource.OCR : TextSource.TEXT_LAYER, false, words))));
    }

    private static CanonicalDocument document(String text) {
        return document(text, 1f);
    }

    @Test
    void anExactUniquePassageIsVerifiedAndCopiedFromTheDocument() {
        EvidenceAnchor anchor = verifier.verify(document("A co-payment of 20% applies."), " co-payment  of 20% ",
                Optional.empty()).orElseThrow();
        assertThat(anchor.verified()).isTrue();
        assertThat(anchor.quote()).isEqualTo("co-payment of 20%");
        assertThat(anchor.span()).isEqualTo(new Span(2, 19));
        assertThat(anchor.pageFrom()).isEqualTo(1);
        assertThat(anchor.regions()).hasSize(1);
    }

    @Test
    void wordsThatAreNotThereAreNeverVerified() {
        CanonicalDocument document = document("A co-payment of 20% applies.");
        assertThat(verifier.verify(document, "a co-payment of 30%", Optional.empty())).isEmpty();
        assertThat(verifier.verify(document, "   ", Optional.empty())).isEmpty();
    }

    @Test
    void aRepeatedPassageIsAmbiguousUnlessItsPlaceIsKnown() {
        CanonicalDocument document = document("thirty days and thirty days");
        assertThat(verifier.verify(document, "thirty days", Optional.empty()).orElseThrow().matchClass())
                .isEqualTo(MatchClass.AMBIGUOUS);
        assertThat(verifier.verify(document, "thirty days", Optional.of(new Span(12, 27))).orElseThrow())
                .satisfies(a -> assertThat(a.verified()).isTrue())
                .satisfies(a -> assertThat(a.span().start()).isEqualTo(16));
        assertThat(verifier.verifyAt(document, new Span(16, 27)).verified()).isTrue();
    }

    @Test
    void aPassageThatCutsAWordOrNumberIsNotVerified() {
        CanonicalDocument document = document("up to Rs. 1,50,000 per claim");
        assertThat(verifier.verify(document, "Rs. 1,50", Optional.empty()).orElseThrow().matchClass())
                .isEqualTo(MatchClass.MISALIGNED);
        assertThat(verifier.verifyAt(document, new Span(0, 4)).verified()).isFalse();
        assertThatThrownBy(() -> verifier.verifyAt(document, new Span(0, 999)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void uncertainRecognitionIsNeverPresentedAsVerified() {
        assertThat(verifier.verify(document("covered up to 2 lakh", 0.4f), "up to 2 lakh", Optional.empty())
                .orElseThrow().matchClass()).isEqualTo(MatchClass.LOW_CONFIDENCE);
        assertThat(verifier.verify(document("covered up to 2 lakh", 0.9f), "up to 2 lakh", Optional.empty())
                .orElseThrow().verified()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
        "Claims are payable,FOUND_ONCE",
        "payable,FOUND_SEVERAL",
        "claims are payable,DIFFERS",
        "the insurer’s decision,DIFFERS",
        "aims are pay,CUTS_A_WORD",
        "Claims are never payable,NOT_FOUND"})
    void saysExactlyWhatWasFound(String quote, Outcome outcome) {
        CanonicalDocument document = document("Claims are payable when payable by the insurer's decision.");
        QuoteCheck check = verifier.check(document, quote);
        assertThat(check.outcome()).isEqualTo(outcome);
        assertThat(check.nearMiss()).allMatch(a -> !a.verified());
        assertThat(check.nearMiss().isEmpty()).isEqualTo(outcome != Outcome.DIFFERS);
    }

    @Test
    void searchesDevanagariAndSupplementaryCharactersByCodePoint() {
        CanonicalDocument document = document("😀 दावे की सूचना 24 घंटे");
        EvidenceAnchor hit = verifier.search(document, "सूचना 24", 10).getFirst();
        assertThat(document.slice(hit.span())).isEqualTo("सूचना 24");
        assertThat(verifier.search(document, "SOOCHNA", 10)).isEmpty();
        assertThat(verifier.search(document("a a a a"), "A", 2)).hasSize(2);
    }

    @Test
    void theExactSearchReportsOverlappingPlaces() {
        assertThat(new ExactQuoteVerifier().find("aaa", "aa")).containsExactly(new Span(0, 2), new Span(1, 3));
        assertThatThrownBy(() -> new ExactQuoteVerifier().find("a", "")).isInstanceOf(IllegalArgumentException.class);
    }
}
