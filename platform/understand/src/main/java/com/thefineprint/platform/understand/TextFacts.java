package com.thefineprint.platform.understand;

import com.thefineprint.core.api.analysis.Block;
import com.thefineprint.core.api.analysis.Clause;
import com.thefineprint.core.api.text.PrintedValues;
import com.thefineprint.platform.understand.KeyValue.Kind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds definitions, references, values and undefined terms by their printed form. No meaning is inferred. */
final class TextFacts {

    private static final String MEANS = "\\s*(?:\\([^)]{1,40}\\)\\s*)?(?:shall\\s+|will\\s+)?"
            + "(?:means?|refers?\\s+to|(?:is|are)\\s+defined\\s+as)\\b";
    private static final Pattern QUOTED_DEFINITION = Pattern.compile("[\"“]([^\"”]{2,60})[\"”]" + MEANS);
    private static final Pattern PLAIN_DEFINITION = Pattern.compile(
            "^(?:[\\d.]+[.)]?\\s+|[(\\[]?[a-zA-Z0-9]{1,4}[)\\].]\\s+)?(\\p{Lu}[\\p{L}\\d/ &-]{2,60}?)" + MEANS);

    private static final Pattern REFERENCE = Pattern.compile(
            "\\b(?i:(clause|section|article|paragraph|annexure|schedule|appendix)s?)\\s+"
            + "(\\d{1,3}(?:\\.\\d{1,3})*|[A-Z](?:\\.\\d{1,3})*|[IVX]{1,5})\\b(?!\\s*%)");
    /** "Section 45 of the Insurance Act, 1938" points to a law, not to a part of the document. */
    private static final Pattern OF_A_LAW = Pattern.compile(
            "^(?:\\s*\\([^)]{1,6}\\))*\\s+of\\s+(?:the\\s+|an?\\s+)?[^.;]{0,90}?\\b(?:Act|Code|Rules|Regulations?)\\b",
            Pattern.DOTALL);

    private static final Map<Kind, Pattern> VALUES = new EnumMap<>(Map.of(
            Kind.AMOUNT, PrintedValues.AMOUNT, Kind.PERCENTAGE, PrintedValues.PERCENTAGE,
            Kind.PERIOD, PrintedValues.PERIOD, Kind.DATE, PrintedValues.DATE));

    private static final Pattern CAPITALISED_PHRASE =
            Pattern.compile("(?<![.:;।\"“)] )(?<![\"“\\d] ?)(?<!^)\\b(\\p{Lu}\\p{Ll}+(?:[ -]\\p{Lu}\\p{Ll}+){1,3})\\b");
    private static final Set<String> NOT_TERMS = Set.of("insurance ombudsman", "supreme court", "high court");

    private TextFacts() {
    }

    static List<Definition> definitions(StructuredDocument document) {
        Map<String, Definition> found = new LinkedHashMap<>();
        for (Block block : document.blocks()) {
            if (block.kind() != Block.Kind.PARAGRAPH) {
                continue;
            }
            Matcher quoted = QUOTED_DEFINITION.matcher(block.text());
            Matcher plain = PLAIN_DEFINITION.matcher(block.text());
            String term = quoted.find() ? quoted.group(1) : plain.find() ? plain.group(1) : null;
            if (term != null && !term.matches("(?i)(this|it|that|the|which|a|an)\\b.*")) {
                found.putIfAbsent(term.strip(), new Definition(term.strip(), block.span(), block.clauseId(), List.of()));
            }
        }
        return found.values().stream().map(d -> withUses(document, d)).toList();
    }

    private static Definition withUses(StructuredDocument document, Definition definition) {
        Pattern use = wholeWord(definition.term());
        List<String> clauses = document.blocks().stream()
                .filter(b -> b.kind() != Block.Kind.CONTENTS && !b.clauseId().equals(definition.clauseId()))
                .filter(b -> use.matcher(b.text()).find()).map(Block::clauseId).distinct().toList();
        return new Definition(definition.term(), definition.span(), definition.clauseId(), clauses);
    }

    static Pattern wholeWord(String term) {
        return Pattern.compile("(?<![\\p{L}\\d])" + Pattern.quote(term) + "(?:s|es)?(?![\\p{L}\\d])");
    }

    static List<Reference> references(StructuredDocument document) {
        List<Reference> found = new ArrayList<>();
        for (Block block : document.blocks()) {
            if (block.kind() != Block.Kind.PARAGRAPH) {
                continue;
            }
            Matcher m = REFERENCE.matcher(block.text());
            while (m.find()) {
                String word = m.group(1).toLowerCase(Locale.ROOT);
                boolean separatePaper = Set.of("annexure", "schedule", "appendix").contains(word);
                boolean plainLetter = m.group(2).matches("[A-Z]");
                if (OF_A_LAW.matcher(block.text().substring(m.end())).find()
                        || Character.isLowerCase(m.group().charAt(0)) && plainLetter) {
                    continue;
                }
                String target = document.uniqueLabel(m.group(1) + " " + m.group(2))
                        .or(() -> separatePaper ? Optional.empty() : document.uniqueLabel(m.group(2)))
                        .map(Clause::id).orElse("");
                if (!target.equals(block.clauseId())) {
                    found.add(new Reference(m.group(), block.locate(m.start(), m.end()), block.clauseId(), target));
                }
            }
        }
        return found;
    }

    static List<KeyValue> values(StructuredDocument document) {
        List<KeyValue> found = new ArrayList<>();
        for (Block block : document.blocks()) {
            if (block.kind() != Block.Kind.PARAGRAPH) {
                continue;
            }
            VALUES.forEach((kind, pattern) -> {
                Matcher m = pattern.matcher(block.text());
                while (m.find()) {
                    found.add(new KeyValue(kind, m.group().strip(), block.locate(m.start(), m.end()), block.clauseId()));
                }
            });
        }
        found.sort(Comparator.comparingInt(v -> v.span().start()));
        return found;
    }

    /** Phrases printed like defined terms, at least twice, for which no definition was found. Most frequent first. */
    static List<String> undefinedTerms(StructuredDocument document, List<Definition> definitions) {
        Set<String> headings = new HashSet<>(NOT_TERMS);
        document.clauses().forEach(c -> headings.add(c.heading().toLowerCase(Locale.ROOT)));
        headings.add(document.title().toLowerCase(Locale.ROOT));
        Map<String, Integer> counts = new HashMap<>();
        for (Block block : document.blocks()) {
            if (block.kind() != Block.Kind.PARAGRAPH) {
                continue;
            }
            Matcher m = CAPITALISED_PHRASE.matcher(block.text());
            while (m.find()) {
                counts.merge(m.group(1).replaceFirst("^(?:The|This|Any|Each|All|No|If|In|For|Where|Such) ", ""), 1,
                        Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .filter(e -> e.getValue() >= 2 && e.getKey().contains(" "))
                .filter(e -> !headings.contains(e.getKey().toLowerCase(Locale.ROOT)))
                .filter(e -> definitions.stream().noneMatch(d -> related(d.term(), e.getKey())))
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(8).map(Map.Entry::getKey).toList();
    }

    private static boolean related(String term, String phrase) {
        String a = term.toLowerCase(Locale.ROOT);
        String b = phrase.toLowerCase(Locale.ROOT);
        return a.contains(b) || b.contains(a);
    }
}
