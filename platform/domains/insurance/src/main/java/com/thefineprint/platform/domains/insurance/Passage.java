package com.thefineprint.platform.domains.insurance;

import com.thefineprint.core.api.analysis.Block;
import com.thefineprint.core.api.analysis.Clause;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One sentence of a clause.
 *
 * @param from index of its first character in the block's text
 * @param context headings above it, joined
 */
record Passage(Clause clause, Block block, int from, String text, String context) {

    private static final Pattern SENTENCE_END = Pattern.compile(
            "(?<!\\b(?:Rs|No|Nos|Dr|Mr|Ms|Mrs|St|Ltd|viz|etc|i\\.e|e\\.g|approx|vs|Sr|Cl|Sec))(?<!\\b\\p{L})(?<!\\d)"
            + "[.।](?=\\s+[\\p{Lu}\\p{Lo}\"“(\\[])|(?<=\\p{L}{3}[)%]?|\\d{3}|%|\\))[.](?=\\s+\\p{Lu}\\p{Ll})");
    private static final Pattern DEFINITION = Pattern.compile(
            "^.{0,130}?(?:\\bmeans?\\b|\\brefers? to\\b|\\b(?:is|are) defined as\\b)", Pattern.DOTALL);

    static List<Passage> of(Clause clause, String context) {
        List<Passage> passages = new ArrayList<>();
        for (Block block : clause.blocks()) {
            if (block.kind() != Block.Kind.PARAGRAPH) {
                continue;
            }
            Matcher end = SENTENCE_END.matcher(block.text());
            int from = 0;
            while (end.find()) {
                from = add(passages, clause, block, from, end.end(), context);
            }
            add(passages, clause, block, from, block.text().length(), context);
        }
        return passages;
    }

    private static int add(List<Passage> passages, Clause clause, Block block, int from, int to, String context) {
        int start = from;
        while (start < to && Character.isWhitespace(block.text().charAt(start))) {
            start++;
        }
        if (start < to) {
            passages.add(new Passage(clause, block, start, block.text().substring(start, to), context));
        }
        return to;
    }

    /** True for "X means ...", which explains a word but grants or takes away nothing by itself. */
    boolean definition() {
        return DEFINITION.matcher(block.text()).find();
    }

    int to() {
        return from + text.length();
    }
}
