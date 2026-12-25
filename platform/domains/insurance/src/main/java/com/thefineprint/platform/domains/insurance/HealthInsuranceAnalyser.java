package com.thefineprint.platform.domains.insurance;

import com.thefineprint.core.api.analysis.Block;
import com.thefineprint.core.api.analysis.Clause;
import com.thefineprint.core.api.analysis.DocumentView;
import com.thefineprint.core.api.analysis.DomainAnalysis;
import com.thefineprint.core.api.analysis.ExtractedValue;
import com.thefineprint.core.api.analysis.FindingCandidate;
import com.thefineprint.core.api.analysis.FindingCategory;
import com.thefineprint.core.api.analysis.MissingTopic;
import com.thefineprint.core.api.spi.DomainAnalyser;
import com.thefineprint.core.api.text.PrintedValues;
import com.thefineprint.core.api.text.Span;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the provisions of a health-insurance policy that usually matter most to the person insured. */
public final class HealthInsuranceAnalyser implements DomainAnalyser {

    private static final Map<Pattern, Double> SIGNS = new LinkedHashMap<>();

    static {
        SIGNS.put(Rule.words("health insurance|medi-?claim|medical insurance"), 0.35);
        SIGNS.put(Rule.words("\\bsum insured\\b"), 0.2);
        SIGNS.put(Rule.words("\\bhospitali[sz]ation\\b"), 0.2);
        SIGNS.put(Rule.words("\\bpre-?existing (?:disease|condition)"), 0.15);
        SIGNS.put(Rule.words("\\bwaiting period"), 0.1);
        SIGNS.put(Rule.words("\\binsured person\\b"), 0.1);
        SIGNS.put(Rule.words("\\bpolicy ?(?:holder|schedule)\\b"), 0.1);
        SIGNS.put(Rule.words("\\bdeath benefit\\b|\\blife assured\\b|\\bmaturity benefit\\b"), -0.4);
        SIGNS.put(Rule.words("\\binsured vehicle\\b|\\bown damage\\b|\\bmotor insurance\\b"), -0.6);
    }

    private static final Pattern EXCLUSION_CONTEXT =
            Rule.words("exclu(?:sion|ded)|not covered|not payable|will not pay|excl\\s*-?\\s*\\d");
    private static final Pattern WAITING_CONTEXT = Rule.words("waiting|excl\\s*-?\\s*0?[123]\\b");
    private static final Pattern EXCEPTION = Rule.words("\\b(?:unless|except|other than|does not apply)\\b");
    private static final Pattern CODE = Rule.words("\\s*[-–(]*\\s*\\(?\\s*(?:code\\s*[-–:]?\\s*)?excl\\s*-?\\s*\\d{1,2}\\s*\\)?");
    private static final Pattern ASSOCIATED = Rule.words("\\bassociated medical expenses\\b");
    private static final int LONGEST_LIST = 900;

    @Override
    public String id() {
        return "health-insurance";
    }

    @Override
    public String displayName() {
        return "Health insurance policy";
    }

    @Override
    public double recognise(DocumentView document) {
        double score = 0;
        for (Map.Entry<Pattern, Double> sign : SIGNS.entrySet()) {
            if (sign.getKey().matcher(document.text()).find()) {
                score += sign.getValue();
            }
        }
        return Math.clamp(score, 0, 1);
    }

    @Override
    public DomainAnalysis analyse(DocumentView document) {
        List<Passage> passages = new ArrayList<>();
        for (Clause clause : document.clauses()) {
            passages.addAll(Passage.of(clause, String.join(" / ", document.headingPath(clause.id()))));
        }
        List<FindingCandidate> found = new ArrayList<>();
        for (Rule rule : HealthRules.ALL) {
            best(rule, passages).ifPresent(p -> found.add(candidate(rule, p)));
        }
        subLimits(document, found);
        exclusions(passages, found);
        undefinedAssociatedExpenses(passages, found);
        return new DomainAnalysis(found, HealthGaps.find(document.text(), found));
    }

    private static Optional<Passage> best(Rule rule, List<Passage> passages) {
        Passage best = null;
        int highest = 0;
        for (Passage passage : passages) {
            int fit = rule.fit(passage);
            if (fit > highest) {
                highest = fit;
                best = passage;
            }
        }
        return Optional.ofNullable(best);
    }

    private static FindingCandidate candidate(Rule rule, Passage passage) {
        List<ExtractedValue> values = rule.values(passage);
        Span evidence = passage.block().locate(passage.from(), passage.to());
        if (rule.includesWhatFollows()) {
            int end = passage.clause().blocks().getLast().span().end();
            if (end - evidence.start() <= LONGEST_LIST) {
                evidence = new Span(evidence.start(), end);
            }
        }
        return new FindingCandidate(rule.id(), rule.category(), rule.title(), rule.explain(values), evidence,
                passage.clause().id(), values, rule.checks(), rule.limitation());
    }

    /** A clause headed "Sub-limits" with amounts in it: each amount keeps the words printed on its line. */
    private static void subLimits(DocumentView document, List<FindingCandidate> found) {
        for (Clause clause : document.clauses()) {
            if (!Rule.words("sub-?limits?").matcher(clause.heading()).find()) {
                continue;
            }
            List<ExtractedValue> values = new ArrayList<>();
            Block first = null;
            Block last = null;
            for (Block block : clause.blocks()) {
                Matcher amount = PrintedValues.AMOUNT.matcher(block.text());
                if (block.kind() == Block.Kind.PARAGRAPH && amount.find()) {
                    String label = block.text().substring(0, amount.start()).replaceAll("[\\s:–-]+$", "").strip();
                    values.add(new ExtractedValue(label.isEmpty() || label.length() > 60 ? "Most that is paid" : label,
                            block.locate(amount.start(), amount.end()), amount.group()));
                    first = first == null ? block : first;
                    last = block;
                }
            }
            if (first != null && last.span().end() - first.span().start() <= LONGEST_LIST) {
                found.add(new FindingCandidate("sub-limits", FindingCategory.FINANCIAL_LIMIT,
                        "Fixed limits for certain treatments",
                        "However large your sum insured is, these treatments are paid only up to the amounts shown.",
                        new Span(first.span().start(), last.span().end()), clause.id(), values,
                        List.of("Compare the amount with a real estimate from a hospital near you."), ""));
                return;
            }
        }
    }

    private static void exclusions(List<Passage> passages, List<FindingCandidate> found) {
        Set<String> seen = new HashSet<>();
        for (Passage passage : passages) {
            String heading = CODE.matcher(passage.clause().heading()).replaceAll("").strip();
            boolean exclusion = EXCLUSION_CONTEXT.matcher(passage.context()).find()
                    || EXCLUSION_CONTEXT.matcher(passage.text()).find();
            boolean saysNo = Rule.words("exclu|not (?:be )?(?:covered|payable|liable|admissible)|will not pay")
                    .matcher(passage.context() + " " + passage.text()).find();
            if (!exclusion || !saysNo || passage.definition() || waitingPeriod(passage)
                    || Rule.words("\\buntil\\b.*\\bexpiry\\b|\\bpremium\\b|\\bfollowing\\s*:\\s*$").matcher(passage.text()).find()) {
                continue;
            }
            String start = passage.text().substring(0, Math.min(passage.text().length(), 200));
            boolean refuses = EXCLUSION_CONTEXT.matcher(passage.context()).find();
            ExclusionTopic topic = ExclusionTopic.ALL.stream()
                    .filter(t -> t.words().matcher(heading + " " + start).find()).findFirst().orElse(null);
            if (topic == null && (!refuses || heading.isEmpty() || EXCLUSION_CONTEXT.matcher(heading).find())) {
                continue;
            }
            String id = topic == null ? "exclusion-" + passage.clause().id() : "exclusion-" + topic.id();
            if (seen.add(id) && seen.add(passage.clause().id() + "@" + passage.block().id())) {
                String explanation = topic == null ? "The policy lists this among the things it does not pay for."
                        : topic.explanation();
                found.add(new FindingCandidate(id, FindingCategory.EXCLUSION, topic == null ? heading : topic.title(),
                        EXCEPTION.matcher(passage.text()).find()
                                ? explanation + " There is an exception in the wording." : explanation,
                        passage.block().locate(passage.from(), passage.to()), passage.clause().id(), List.of(),
                        List.of(), ""));
            }
        }
    }

    /** Judged by the nearest heading: many policies put exclusions and waiting periods in one section. */
    private static boolean waitingPeriod(Passage passage) {
        String nearest = passage.context().substring(passage.context().lastIndexOf(" / ") + 1);
        String start = passage.block().text().substring(0, Math.min(passage.block().text().length(), 90));
        return WAITING_CONTEXT.matcher(nearest).find() && !Rule.words("exclusions").matcher(nearest).find()
                || WAITING_CONTEXT.matcher(start).find();
    }

    /** The phrase decides how much is cut from a claim, so a missing definition is worth pointing out. */
    private static void undefinedAssociatedExpenses(List<Passage> passages, List<FindingCandidate> found) {
        boolean defined = passages.stream().anyMatch(p -> p.definition() && p.block().text()
                .substring(0, Math.min(80, p.block().text().length())).toLowerCase(Locale.ROOT)
                .contains("associated medical expenses"));
        if (defined) {
            return;
        }
        passages.stream().filter(p -> ASSOCIATED.matcher(p.text()).find()).findFirst().ifPresent(p ->
                found.add(new FindingCandidate("associated-expenses-undefined", FindingCategory.AMBIGUITY,
                        "“Associated Medical Expenses” is not defined",
                        "This phrase decides which parts of the bill are reduced, but we did not find its definition in "
                                + "this document.",
                        p.block().locate(p.from(), p.to()), p.clause().id(), List.of(),
                        List.of("Ask the insurer which charges it includes, and get the answer in writing."),
                        "A definition may exist in a paper that was not uploaded.")));
    }
}
