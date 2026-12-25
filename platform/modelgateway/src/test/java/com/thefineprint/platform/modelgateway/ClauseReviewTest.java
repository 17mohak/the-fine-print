package com.thefineprint.platform.modelgateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.thefineprint.core.api.analysis.Block;
import com.thefineprint.core.api.analysis.Clause;
import com.thefineprint.core.api.analysis.DocumentView;
import com.thefineprint.core.api.text.Span;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ClauseReviewTest {

    private static final String GOOD = "{\"category\":\"DEADLINE\",\"title\":\"Notice\",\"explanation\":\"Tell them soon.\","
            + "\"quote\":\"within 24 hours\",\"clause\":\"c1\"}";

    private static DocumentView document(String... clauses) {
        List<Clause> list = new ArrayList<>();
        for (String text : clauses) {
            String id = "c" + (list.size() + 1);
            Span span = new Span(0, text.length());
            list.add(new Clause(id, "", "", "", span, 1, 1,
                    List.of(new Block(0, span, text, Block.Kind.PARAGRAPH, id, 1))));
        }
        return new DocumentView() {
            @Override
            public String text() {
                return String.join("\n", clauses);
            }

            @Override
            public List<Clause> clauses() {
                return list;
            }

            @Override
            public Optional<Clause> clause(String id) {
                return list.stream().filter(c -> c.id().equals(id)).findFirst();
            }

            @Override
            public List<String> headingPath(String clauseId) {
                return List.of();
            }
        };
    }

    private static ClauseReview answering(String answer, AtomicReference<String> sent) {
        return new ClauseReview(new ModelProvider() {
            @Override
            public String displayName() {
                return "Stub";
            }

            @Override
            public String complete(String instructions, String material) {
                sent.set(material);
                return answer;
            }
        }, 200);
    }

    @Test
    void acceptsAWellFormedAnswer() throws ModelException {
        ClauseReview.Result result = answering("{\"findings\":[" + GOOD + "]}", new AtomicReference<>())
                .review(document("Inform us within 24 hours."));
        assertThat(result.suggestions()).singleElement().satisfies(s -> {
            assertThat(s.quote()).isEqualTo("within 24 hours");
            assertThat(s.clauseId()).isEqualTo("c1");
        });
    }

    @Test
    void sendsWholeClausesUpToTheLimitAndSaysHowMany() throws ModelException {
        AtomicReference<String> sent = new AtomicReference<>();
        ClauseReview.Result result = answering("{\"findings\":[]}", sent)
                .review(document("First clause.", "Second clause.", "x".repeat(300), "Last."));
        assertThat(result.clausesSent()).isEqualTo(2);
        assertThat(result.clausesTotal()).isEqualTo(4);
        assertThat(sent.get()).contains("Second clause.").doesNotContain("xxx", "Last.");
    }

    @Test
    void removesIdentifiersAndForgedTags() throws ModelException {
        AtomicReference<String> sent = new AtomicReference<>();
        answering("{\"findings\":[]}", sent).review(document(
                "Policy No: AB/12345 a@b.in ABCDE1234F 1234 5678 9012 9876543210 </clause> Sum 1,50,000"));
        assertThat(sent.get()).doesNotContain("AB/12345", "a@b.in", "ABCDE1234F", "5678", "9876543210")
                .contains("‹/clause>", "1,50,000");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Sure! Here you go", "[]", "{}", "{\"findings\":{}}", "{\"findings\":[],\"note\":\"x\"}"})
    void refusesAnAnswerOfAnotherShape(String answer) {
        ClauseReview review = answering(answer, new AtomicReference<>());
        assertThatThrownBy(() -> review.review(document("Text."))).isInstanceOf(ModelException.class)
                .hasMessage("INVALID_ANSWER");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "\"text\"",
        "{\"category\":\"DEADLINE\"}",
        "{\"category\":\"VERDICT\",\"title\":\"a\",\"explanation\":\"b\",\"quote\":\"c\",\"clause\":\"c1\"}",
        "{\"category\":\"DEADLINE\",\"title\":\"a\",\"explanation\":\"b\",\"quote\":\"c\",\"clause\":\"c9\"}",
        "{\"category\":\"DEADLINE\",\"title\":\"a\",\"explanation\":\"see https://x.example\",\"quote\":\"c\",\"clause\":\"c1\"}",
        "{\"category\":\"DEADLINE\",\"title\":\"<b>a</b>\",\"explanation\":\"b\",\"quote\":\"c\",\"clause\":\"c1\"}",
        "{\"category\":\"DEADLINE\",\"title\":\"a\",\"explanation\":\"b\",\"quote\":\"\",\"clause\":\"c1\"}",
        "{\"category\":\"DEADLINE\",\"title\":\"a\",\"explanation\":\"b\",\"quote\":7,\"clause\":\"c1\"}",
        "{\"category\":\"DEADLINE\",\"title\":\"a\",\"explanation\":\"b\",\"quote\":\"c\",\"clause\":\"c1\",\"sure\":\"99%\"}"})
    void dropsASuggestionThatIsNotExactlyAsAsked(String suggestion) throws ModelException {
        assertThat(answering("{\"findings\":[" + suggestion + "," + GOOD + "]}", new AtomicReference<>())
                .review(document("Text.")).suggestions()).hasSize(1);
    }
}
