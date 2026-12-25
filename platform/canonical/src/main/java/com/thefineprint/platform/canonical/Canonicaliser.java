package com.thefineprint.platform.canonical;

import com.ibm.icu.text.BreakIterator;
import com.ibm.icu.util.ULocale;
import com.thefineprint.core.api.document.ExtractedDocument;
import com.thefineprint.core.api.document.ExtractedPage;
import com.thefineprint.core.api.document.PageWord;
import com.thefineprint.core.api.text.Span;
import com.thefineprint.platform.canonical.CanonicalDocument.Placed;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds the canonical text: joins the lines of a paragraph, repairs words hyphenated at a line end, leaves repeated
 * headers and footers out, and records for every character which word on which page it came from.
 */
public final class Canonicaliser {

    /** What a new provision or list item looks like at the start of a line. */
    private static final Pattern LABEL = Pattern.compile("^(?:"
            + "\\d{1,3}(?:\\.\\d{1,3}){0,5}[.):]"               // 4.  4.2)  4.2.1.
            + "|\\d{1,3}(?:\\.\\d{1,3}){1,5}(?=\\s+\\D)"        // 4.2 Claims
            + "|[A-Z]\\.\\d{1,3}(?:\\.\\d{1,3}){0,4}\\.?"       // C.1.2
            + "|[(\\[]?(?:[a-zA-Z]|[ivxIVX]{1,5}|\\d{1,3})[)\\]]" // (a) iv) 3)
            + "|[a-zA-Z]\\.(?=\\s)"                             // a. text
            + "|[•●▪◦‣■□➢➤✓\\-–](?=\\s)"                        // bullets
            + "|(?:Section|SECTION|Clause|CLAUSE|Article|ARTICLE|Part|PART|Annexure|ANNEXURE|Schedule|SCHEDULE)"
            + "\\s+(?:[A-Z]|\\d{1,3}|[IVX]{1,5})\\b(?=\\s*(?:[:.–-]|$|[A-Z]))"
            + ")");

    private static final Pattern HYPHENATED = Pattern.compile("(?U)\\b(\\w+-\\w+)\\b");

    private static final Pattern PAGE_NUMBER =
            Pattern.compile("(?i)(?:page\\s*)?[-–|]?\\s*\\d{1,4}\\s*(?:(?:of|/|\\|)\\s*\\d{1,4})?\\s*[-–|]?");

    /** Prefixes after which insurance and contract wording keeps the hyphen: co-payment, pre-existing, non-medical. */
    private static final Set<String> HYPHEN_PREFIXES =
            Set.of("co", "pre", "non", "post", "re", "self", "sub", "in", "out", "day", "anti", "mid", "multi", "well");

    /** One printed line before joining. */
    private record Line(int page, float pageWidth, List<Integer> words, String text, float x0, float y0, float x1,
            float y1, float size, boolean bold, int breakBefore) {
    }

    private final List<Placed> words = new ArrayList<>();
    private final StringBuilder text = new StringBuilder();
    private final List<TextLine> output = new ArrayList<>();
    private int[] origin = new int[4096];
    private int length;

    private Canonicaliser() {
    }

    public static CanonicalDocument canonicalise(ExtractedDocument document) {
        return new Canonicaliser().build(document);
    }

    private CanonicalDocument build(ExtractedDocument document) {
        List<Line> lines = new ArrayList<>();
        for (ExtractedPage page : document.pages()) {
            lines.addAll(lines(page));
        }
        Set<Line> running = runningLines(lines, document.pages().size());
        lines.stream().filter(l -> isPageNumber(l, document.pages().get(l.page() - 1).height())).forEach(running::add);
        Set<String> hyphenated = new HashSet<>();
        for (Line line : lines) {
            Matcher m = HYPHENATED.matcher(line.text());
            while (m.find()) {
                hyphenated.add(m.group(1).toLowerCase(Locale.ROOT));
            }
        }
        Line previous = null;
        for (Line line : lines) {
            if (running.contains(line) || line.text().isEmpty()) {
                continue;
            }
            boolean paragraph = previous == null || startsParagraph(previous, line);
            if (previous != null) {
                separate(previous, line, paragraph, hyphenated);
            }
            int start = length;
            append(line);
            output.add(new TextLine(new Span(start, length), line.text(), line.page(), line.size(), line.bold(),
                    paragraph));
            previous = line;
        }
        List<PageRegion> left = running.stream()
                .map(l -> new PageRegion(l.page(), l.x0(), l.y0(), l.x1(), l.y1())).toList();
        return new CanonicalDocument(document, text.toString(), Arrays.copyOf(origin, length), words, output, left);
    }

    private List<Line> lines(ExtractedPage page) {
        List<Line> lines = new ArrayList<>();
        List<Integer> current = new ArrayList<>();
        for (PageWord word : page.words()) {
            if (word.breakBefore() > 0 && !current.isEmpty()) {
                lines.add(line(page, current));
                current = new ArrayList<>();
            }
            words.add(new Placed(page.number(), word));
            current.add(words.size() - 1);
        }
        if (!current.isEmpty()) {
            lines.add(line(page, current));
        }
        return lines;
    }

    private Line line(ExtractedPage page, List<Integer> indexes) {
        StringBuilder joined = new StringBuilder();
        float x0 = Float.MAX_VALUE;
        float y0 = Float.MAX_VALUE;
        float x1 = 0;
        float y1 = 0;
        float size = 0;
        boolean bold = true;
        for (int index : indexes) {
            PageWord w = words.get(index).word();
            String clean = TextNormaliser.word(w.text());
            if (!joined.isEmpty() && !clean.isEmpty() && !continuesWord(clean)) {
                joined.append(' ');
            }
            joined.append(clean);
            x0 = Math.min(x0, w.x0());
            y0 = Math.min(y0, w.y0());
            x1 = Math.max(x1, w.x1());
            y1 = Math.max(y1, w.y1());
            size = Math.max(size, w.size());
            bold &= w.bold();
        }
        return new Line(page.number(), page.width(), List.copyOf(indexes), joined.toString(), x0, y0, x1, y1, size,
                bold, words.get(indexes.getFirst()).word().breakBefore());
    }

    /** A stray combining mark belongs to the word before it, never to a space (SYSTEM_DESIGN 2.1, separator policy). */
    private static boolean continuesWord(String word) {
        int first = word.codePointAt(0);
        int type = Character.getType(first);
        return type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
                || first == 0x200C || first == 0x200D;
    }

    private static boolean isPageNumber(Line line, float pageHeight) {
        boolean margin = line.y1() < pageHeight * 0.08f || line.y0() > pageHeight * 0.92f;
        return margin && PAGE_NUMBER.matcher(line.text()).matches();
    }

    /** Lines near the top or bottom edge that repeat, apart from their digits, on many pages. */
    private static Set<Line> runningLines(List<Line> lines, int pageCount) {
        if (pageCount < 3) {
            return new HashSet<>();
        }
        Map<Integer, List<Line>> byPage = new HashMap<>();
        lines.forEach(l -> byPage.computeIfAbsent(l.page(), p -> new ArrayList<>()).add(l));
        Map<String, Set<Integer>> pages = new HashMap<>();
        List<Line> candidates = new ArrayList<>();
        for (List<Line> page : byPage.values()) {
            for (int i = 0; i < page.size(); i++) {
                if (i < 3 || i >= page.size() - 3) {
                    Line line = page.get(i);
                    candidates.add(line);
                    pages.computeIfAbsent(pattern(line), k -> new HashSet<>()).add(line.page());
                }
            }
        }
        int needed = Math.max(3, (byPage.size() + 1) / 2);
        Set<Line> running = new HashSet<>();
        for (Line line : candidates) {
            if (pages.get(pattern(line)).size() >= needed) {
                running.add(line);
            }
        }
        return running;
    }

    /** Position is part of the pattern, so an ordinary repeated sentence in the middle of a page does not match. */
    private static String pattern(Line line) {
        return line.text().toLowerCase(Locale.ROOT).replaceAll("\\d+", "#") + "@" + Math.round(line.y0() / 12f);
    }

    private static boolean startsParagraph(Line previous, Line line) {
        boolean sentenceEnded = previous.text().matches("(?s).*[.:;!?।]['\"”’)]?$");
        if (labelled(line, sentenceEnded)) {
            return true;
        }
        boolean differentStyle = previous.bold() != line.bold() || Math.abs(previous.size() - line.size()) > 1.2f;
        if (differentStyle) {
            return true;
        }
        if (previous.page() != line.page()) {
            return sentenceEnded;
        }
        float height = Math.max(previous.y1() - previous.y0(), 1f);
        float gap = line.y0() - previous.y1();
        if (gap > height * 0.8f || gap < -height * 3) {
            return true; // a visible blank, or a jump back up to another column or cell
        }
        boolean endsShort = previous.x1() < line.x1() - line.pageWidth() * 0.12f;
        return sentenceEnded && (endsShort || line.breakBefore() == 2);
    }

    /**
     * A label at the start of a line, unless the line merely continues a sentence: "thirty / (30) days" and "as set out
     * in / Section 4.2" both begin with something that looks like a label.
     */
    private static boolean labelled(Line line, boolean afterSentence) {
        Matcher label = LABEL.matcher(line.text());
        if (!label.find()) {
            return false;
        }
        if (afterSentence || line.bold()) {
            return true;
        }
        String rest = line.text().substring(label.end()).strip();
        boolean numbered = label.group().chars().anyMatch(Character::isDigit);
        boolean named = Character.isLetter(label.group().charAt(0)) && label.group().length() > 6;
        boolean continues = !rest.isEmpty() && Character.isLowerCase(rest.codePointAt(0));
        return !named && !(numbered && continues);
    }

    private void separate(Line previous, Line line, boolean paragraph, Set<String> hyphenated) {
        if (paragraph) {
            append("\n\n", -1);
            return;
        }
        int before = text.length() - 1;
        boolean hyphen = text.charAt(before) == '-' || text.charAt(before) == '\u2010';
        if (hyphen && before > 0 && Character.isLetter(text.charAt(before - 1))
                && Character.isLowerCase(line.text().codePointAt(0))) {
            String head = lastWord(previous.text().substring(0, previous.text().length() - 1));
            String tail = firstWord(line.text());
            boolean keep = HYPHEN_PREFIXES.contains(head) || hyphenated.contains(head + "-" + tail);
            if (!keep) {
                text.setLength(before);
                length--;
                TextLine last = output.removeLast();
                output.add(new TextLine(new Span(last.span().start(), length), last.text(), last.page(), last.size(),
                        last.bold(), last.paragraphStart()));
            }
            return; // either way the two halves touch
        }
        append(" ", -1);
    }

    private static String lastWord(String line) {
        return line.replaceAll("(?U)^.*\\W", "").toLowerCase(Locale.ROOT);
    }

    private static String firstWord(String line) {
        return line.replaceAll("(?U)\\W.*$", "").toLowerCase(Locale.ROOT);
    }

    private void append(Line line) {
        boolean first = true;
        for (List<Integer> group : groups(line)) {
            if (!first) {
                append(" ", -1);
            }
            first = false;
            if (group.size() == 1) {
                append(TextNormaliser.word(words.get(group.getFirst()).word().text()), group.getFirst());
            } else {
                appendJoined(group);
            }
        }
    }

    /** Words that touch: normally one each, but a stray combining mark joins the word before it. */
    private List<List<Integer>> groups(Line line) {
        List<List<Integer>> groups = new ArrayList<>();
        for (int index : line.words()) {
            String clean = TextNormaliser.word(words.get(index).word().text());
            if (clean.isEmpty()) {
                continue;
            }
            if (!groups.isEmpty() && continuesWord(clean)) {
                groups.getLast().add(index);
            } else {
                groups.add(new ArrayList<>(List.of(index)));
            }
        }
        return groups;
    }

    /** Normalises across word borders one character cluster at a time; a cluster belongs to the word it starts in. */
    private void appendJoined(List<Integer> group) {
        StringBuilder raw = new StringBuilder();
        List<Integer> owner = new ArrayList<>();
        for (int index : group) {
            String word = words.get(index).word().text();
            raw.append(word);
            for (int i = 0; i < word.length(); i++) {
                owner.add(index);
            }
        }
        String joined = raw.toString();
        BreakIterator clusters = BreakIterator.getCharacterInstance(ULocale.ROOT);
        clusters.setText(joined);
        int start = clusters.first();
        for (int end = clusters.next(); end != BreakIterator.DONE; start = end, end = clusters.next()) {
            append(TextNormaliser.word(joined.substring(start, end)), owner.get(start));
        }
    }

    private void append(String value, int word) {
        text.append(value);
        int added = value.codePointCount(0, value.length());
        if (length + added > origin.length) {
            origin = Arrays.copyOf(origin, Math.max(origin.length * 2, length + added));
        }
        Arrays.fill(origin, length, length + added, word);
        length += added;
    }
}
