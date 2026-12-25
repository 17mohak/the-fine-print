package com.thefineprint.platform.canonical;

import static com.thefineprint.platform.canonical.Pages.canonical;
import static org.assertj.core.api.Assertions.assertThat;

import com.thefineprint.core.api.document.ExtractedDocument;
import com.thefineprint.core.api.text.Span;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Cases from the test catalogue in SYSTEM_DESIGN 2.7 that apply to building the text. */
class CanonicaliserTest {

    private static Span find(CanonicalDocument document, String words) {
        int unit = document.text().indexOf(words);
        assertThat(unit).as("'%s' in '%s'", words, document.text()).isNotNegative();
        int start = document.text().codePointCount(0, unit);
        return new Span(start, start + words.codePointCount(0, words.length()));
    }

    @Test
    void joinsWrappedLinesAndKeepsParagraphsApart() {
        assertThat(canonical("4.1 Claims are payable\nafter thirty\n(30) days of cover.\n4.2 Notice is required.").text())
                .isEqualTo("4.1 Claims are payable after thirty (30) days of cover.\n\n4.2 Notice is required.");
    }

    @Test
    void aReferenceAtTheStartOfALineDoesNotStartAParagraph() {
        assertThat(canonical("The limits are set out in\nSection 4 Benefits and in\nClause 6.1 above.").text())
                .doesNotContain("\n\n");
    }

    @ParameterizedTest
    @CsvSource({
        "the exclu-, sion applies, the exclusion applies",
        "a pre-, existing disease, a pre-existing disease",
        "a co-, payment of, a co-payment of"})
    void repairsWordsHyphenatedAtALineEnd(String first, String second, String joined) {
        assertThat(canonical(first + "\n" + second).text()).isEqualTo(joined);
    }

    @Test
    void keepsAHyphenTheDocumentUsesElsewhere() {
        assertThat(canonical("An add-on cover is an add-\non that you buy.").text()).contains("an add-on that");
    }

    @Test
    void expandsLigaturesAndDropsSoftHyphens() {
        assertThat(canonical("the \uFB01nal of\uFB01ce bene\u00ADfit").text()).isEqualTo("the final office benefit");
    }

    @Test
    void leavesRepeatedHeadersAndPageNumbersOut() {
        CanonicalDocument document = canonical(
                "Example Insurance\nThe first page says that cover\nPage 1 of 3",
                "Example Insurance\ncontinues on the second page.\nPage 2 of 3",
                "Example Insurance\nA third page.\nPage 3 of 3");
        assertThat(document.text())
                .isEqualTo("The first page says that cover continues on the second page.\n\nA third page.");
        assertThat(document.runningLines()).hasSize(6);
    }

    @Test
    void leavesAPageNumberOutOfAShortDocument() {
        String blankLines = "\n".repeat(53);
        CanonicalDocument document = canonical("Cover starts here.\n24 beds" + blankLines + "Page 1 of 1");
        assertThat(document.text()).contains("24 beds").doesNotContain("Page 1");
        assertThat(document.runningLines()).hasSize(1);
    }

    @Test
    void aPassageAcrossPagesKeepsBothPlaces() {
        CanonicalDocument document = canonical("Cover starts on the first page and", "ends on the second page.");
        Span span = find(document, "first page and ends on");
        assertThat(document.pageAt(span.start())).isEqualTo(1);
        assertThat(document.pageAt(span.end() - 1)).isEqualTo(2);
        assertThat(document.regions(span)).extracting(PageRegion::page).containsExactly(1, 2);
    }

    @Test
    void regionsCoverExactlyTheWordsOfThePassage() {
        CanonicalDocument document = canonical("alpha beta gamma delta");
        List<PageRegion> regions = document.regions(find(document, "beta gamma"));
        assertThat(regions).singleElement().satisfies(r -> {
            assertThat(r.x0()).isEqualTo(40 + 25 + 3);
            assertThat(r.x1()).isEqualTo(40 + 25 + 3 + 20 + 3 + 25);
        });
    }

    @Test
    void aStrayVowelSignJoinsTheWordBeforeIt() {
        // G1, G8: the reader reported the matra as a separate word.
        CanonicalDocument document = canonical("क|\u093F|राया");
        assertThat(document.text()).isEqualTo("कि राया");
        assertThat(document.cleanCut(1)).as("between the consonant and its vowel sign").isFalse();
    }

    @Test
    void neverCutsAConjunctAWordOrANumber() {
        CanonicalDocument document = canonical("क्षति 15,000 rupees");
        assertThat(document.cleanCut(2)).as("inside a conjunct (G2)").isFalse();
        int number = document.text().indexOf("15,000");
        assertThat(document.cleanCut(number)).isTrue();
        assertThat(document.cleanCut(number + 2)).as("before the separator").isFalse();
        assertThat(document.cleanCut(number + 3)).as("after the separator").isFalse();
        assertThat(document.cleanCut(document.text().indexOf("pees"))).isFalse();
    }

    @Test
    void theWorkersWordsAreNeverChanged() {
        ExtractedDocument source = Pages.of("bene\u00ADfit \uFB01nal");
        CanonicalDocument document = Canonicaliser.canonicalise(source);
        assertThat(document.source()).isEqualTo(Pages.of("bene\u00ADfit \uFB01nal")); // G9
    }

    @Test
    void everyCharacterLeadsBackToAPageForRandomText() {
        String[] pieces = {"cover", "क्षति", "कि", "\u093F", "\uFB01ne", "a-", "15,000", "😀", "(a)", "4.2", "x\u0301", "\n",
            "\n", "\u00AD", "Clause"};
        Random random = new Random(42);
        for (int round = 0; round < 300; round++) {
            StringBuilder page = new StringBuilder();
            for (int i = 0; i < 40; i++) {
                page.append(pieces[random.nextInt(pieces.length)]).append(' ');
            }
            CanonicalDocument document = canonical(page.toString(), page.reverse().toString());
            assertThat(document.length()).isEqualTo(document.text().codePointCount(0, document.text().length()));
            int previousEnd = 0;
            for (TextLine line : document.lines()) {
                assertThat(line.span().start()).isGreaterThanOrEqualTo(previousEnd);
                previousEnd = line.span().end();
            }
            assertThat(previousEnd).isLessThanOrEqualTo(document.length());
            assertThat(document.regions(new Span(0, document.length()))).isNotEmpty();
        }
    }
}
