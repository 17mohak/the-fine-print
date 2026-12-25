package com.thefineprint.platform.domains.insurance;

import com.thefineprint.core.api.analysis.ExtractedValue;
import com.thefineprint.core.api.analysis.FindingCategory;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Recognises one kind of provision by its wording. */
final class Rule {

    private final String id;
    private final FindingCategory category;
    private final String title;
    private Pattern when;
    private Pattern unless;
    private Pattern under;
    private boolean underRequired;
    private Pattern value;
    private boolean valueRequired;
    private String valueLabel = "";
    private boolean everyValue;
    private boolean definitions;
    private boolean withWhatFollows;
    private String explanation = "";
    private String explanationWithoutValue = "";
    private String limitation = "";
    private final List<String> checks = new ArrayList<>();

    private Rule(String id, FindingCategory category, String title) {
        this.id = id;
        this.category = category;
        this.title = title;
    }

    static Rule rule(String id, FindingCategory category, String title) {
        return new Rule(id, category, title);
    }

    static Pattern words(String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.DOTALL);
    }

    /** The sentence must contain this. */
    Rule when(String regex) {
        when = words(regex);
        return this;
    }

    Rule unless(String regex) {
        unless = words(regex);
        return this;
    }

    /** Prefers sentences below a heading like this. */
    Rule under(String regex) {
        under = words(regex);
        return this;
    }

    /** Accepts only sentences below a heading like this. */
    Rule onlyUnder(String regex) {
        underRequired = true;
        return under(regex);
    }

    /** Reads the first such value of the sentence. */
    Rule value(String label, Pattern pattern) {
        valueLabel = label;
        value = pattern;
        return this;
    }

    /** Accepts only sentences that contain such a value. */
    Rule needsValue(String label, Pattern pattern) {
        valueRequired = true;
        return value(label, pattern);
    }

    /** Reads every such value of the sentence, in order. */
    Rule everyValue() {
        everyValue = true;
        return this;
    }

    /** Looks at definitions instead of provisions. */
    Rule inDefinitions() {
        definitions = true;
        return this;
    }

    /** The passage includes the rest of the clause when that is short, for example a list. */
    Rule withWhatFollows() {
        withWhatFollows = true;
        return this;
    }

    /** What such a provision does. {@code {v}} stands for the value as printed. */
    Rule says(String text) {
        explanation = text;
        explanationWithoutValue = text;
        return this;
    }

    Rule saysWithoutValue(String text) {
        explanationWithoutValue = text;
        return this;
    }

    Rule check(String text) {
        checks.add(text);
        return this;
    }

    Rule limitation(String text) {
        limitation = text;
        return this;
    }

    String id() {
        return id;
    }

    FindingCategory category() {
        return category;
    }

    String title() {
        return title;
    }

    boolean includesWhatFollows() {
        return withWhatFollows;
    }

    List<String> checks() {
        return checks;
    }

    String limitation() {
        return limitation;
    }

    /** How well a sentence fits: 0 when it does not. */
    int fit(Passage passage) {
        if (passage.definition() != definitions || !when.matcher(passage.text()).find()
                || unless != null && unless.matcher(passage.text()).find()) {
            return 0;
        }
        boolean below = under != null && under.matcher(passage.context()).find();
        boolean hasValue = value != null && value.matcher(passage.text()).find();
        if (underRequired && !below || valueRequired && !hasValue) {
            return 0;
        }
        return 1 + (below ? 2 : 0) + (hasValue ? 1 : 0);
    }

    /** The value nearest after the words that triggered the rule, else the first one; or all of them. */
    List<ExtractedValue> values(Passage passage) {
        if (value == null) {
            return List.of();
        }
        Matcher trigger = when.matcher(passage.text());
        int from = trigger.find() ? trigger.start() : 0;
        Matcher m = value.matcher(passage.text());
        if (everyValue) {
            List<ExtractedValue> all = new ArrayList<>();
            while (m.find()) {
                all.add(read(passage, m));
            }
            return all;
        }
        if (!m.find(from) && !m.find(0)) {
            return List.of();
        }
        return List.of(read(passage, m));
    }

    private ExtractedValue read(Passage passage, Matcher m) {
        return new ExtractedValue(valueLabel,
                passage.block().locate(passage.from() + m.start(), passage.from() + m.end()), m.group());
    }

    String explain(List<ExtractedValue> values) {
        return values.isEmpty() ? explanationWithoutValue : explanation.replace("{v}", values.stream()
                .map(v -> v.text().replaceAll("\\s+", " ")).distinct().collect(Collectors.joining(" and ")));
    }
}
