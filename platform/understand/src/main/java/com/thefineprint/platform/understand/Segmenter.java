package com.thefineprint.platform.understand;

import com.thefineprint.core.api.analysis.Block;
import com.thefineprint.core.api.analysis.Clause;
import com.thefineprint.core.api.text.Span;
import com.thefineprint.platform.canonical.CanonicalDocument;
import com.thefineprint.platform.canonical.TextLine;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Divides canonical text into numbered or titled clauses, using printed numbers, type size and weight. */
public final class Segmenter {

    /** "4.", "4.2", "4.2.1)", "C.1", "Section B", "ANNEXURE II:". A bare "30 days" is not a label. */
    private static final Pattern LABEL = Pattern.compile("^(?:"
            + "(?<named>(?i:Section|Clause|Article|Part|Annexure|Schedule|Appendix|Chapter)\\s+"
            + "(?:\\d{1,3}(?:\\.\\d{1,3})*|[A-Z]|[IVX]{1,5}))(?=[\\s.:)–-]|$)[.:)]?\\s*[–:-]?\\s*"
            + "|(?<number>\\d{1,3}(?:\\.\\d{1,3}){1,5}|[A-Z]\\.\\d{1,3}(?:\\.\\d{1,3}){0,4})[.):]?\\s+"
            + "|(?<single>\\d{1,3}|[A-Z])[.):]\\s+)(?<rest>\\S.*)?$", Pattern.DOTALL);

    private static final Pattern STARTS_A_PROVISION = Pattern.compile("^[\\p{Lu}\\p{Lo}\"“‘'(\\[₹\\d].*", Pattern.DOTALL);
    private static final Pattern RUN_IN_HEADING = Pattern.compile("^(\\p{Lu}[^.:;।]{2,80}):\\s+\\S.*", Pattern.DOTALL);
    private static final Pattern CONTENTS_LINE = Pattern.compile("(?:\\.\\s?){4,}\\s*\\d{1,3}\\b");
    private static final Pattern CONTENTS_TITLE = Pattern.compile("(?i)(table of )?contents|index|विषय[ -]?सूची");
    private static final int MAX_HEADING = 140;

    private record Raw(Span span, String text, int page, float size, boolean bold) {
    }

    private static final class Open {
        private final String id;
        private final String label;
        private final String heading;
        private final String parentId;
        private final int depth;
        private final float size;
        private final int start;
        private final int page;
        private final List<Block> blocks = new ArrayList<>();

        private Open(String id, String label, String heading, String parentId, int depth, float size, Raw raw) {
            this.id = id;
            this.label = label;
            this.heading = heading;
            this.parentId = parentId;
            this.depth = depth;
            this.size = size;
            this.start = raw.span().start();
            this.page = raw.page();
        }
    }

    private final CanonicalDocument document;
    private final float bodySize;
    private final List<Open> clauses = new ArrayList<>();
    private final Deque<Open> enclosing = new ArrayDeque<>();
    private String title = "";
    private int blockCount;

    private Segmenter(CanonicalDocument document) {
        this.document = document;
        this.bodySize = bodySize(document);
    }

    public static StructuredDocument segment(CanonicalDocument document) {
        return new Segmenter(document).build();
    }

    private StructuredDocument build() {
        boolean inContents = false;
        int contentsPage = 0;
        for (Raw raw : paragraphs()) {
            boolean headingLike = headingLike(raw);
            if (CONTENTS_TITLE.matcher(raw.text().strip()).matches()) {
                inContents = true;
                contentsPage = raw.page();
                add(raw, Block.Kind.CONTENTS);
                continue;
            }
            boolean pageReference = raw.text().matches("(?s).*\\s\\d{1,3}$") && raw.text().length() < MAX_HEADING;
            if (CONTENTS_LINE.matcher(raw.text()).find()
                    || inContents && raw.page() == contentsPage && pageReference) {
                add(raw, Block.Kind.CONTENTS);
                continue;
            }
            inContents = false;
            if (title.isEmpty() && clauses.size() <= 1 && raw.page() == 1 && raw.size() > bodySize * 1.25f
                    && !LABEL.matcher(raw.text()).matches()) {
                title = raw.text();
                add(raw, Block.Kind.HEADING);
                continue;
            }
            Matcher label = LABEL.matcher(raw.text());
            if (label.matches() && isLabel(label, headingLike)) {
                openLabelled(raw, label, headingLike);
            } else if (headingLike) {
                openTitled(raw);
            } else {
                add(raw, Block.Kind.PARAGRAPH);
            }
        }
        List<Clause> result = new ArrayList<>();
        for (Open open : clauses) {
            if (!open.blocks.isEmpty()) {
                Block last = open.blocks.getLast();
                result.add(new Clause(open.id, open.label, open.heading, open.parentId,
                        new Span(open.start, last.span().end()), open.page,
                        document.pageAt(Math.max(last.span().end() - 1, 0)), open.blocks));
            }
        }
        return new StructuredDocument(document, title, result);
    }

    private static boolean isLabel(Matcher label, boolean headingLike) {
        String rest = label.group("rest");
        if (label.group("named") != null) {
            // "Section 4 applies to..." is a sentence; "Section 4 Benefits" and "Section 4: Benefits" are headings.
            return headingLike || rest == null;
        }
        if (rest == null) {
            return false;
        }
        return headingLike || STARTS_A_PROVISION.matcher(rest).matches();
    }

    private void openLabelled(Raw raw, Matcher matcher, boolean headingLike) {
        String named = matcher.group("named");
        String label = named != null ? named
                : matcher.group("number") != null ? matcher.group("number") : matcher.group("single");
        String rest = matcher.group("rest") == null ? "" : matcher.group("rest").strip();
        int depth = named != null ? 1 : 2 + (int) label.chars().filter(c -> c == '.').count();
        String heading = "";
        if (headingLike) {
            heading = rest;
        } else {
            Matcher runIn = RUN_IN_HEADING.matcher(rest);
            if (runIn.matches()) {
                heading = runIn.group(1);
            }
        }
        if (named != null) {
            enclosing.clear();
        }
        while (!enclosing.isEmpty() && !enclosing.peek().label.isEmpty() && enclosing.peek().depth >= depth) {
            enclosing.pop();
        }
        // An unnumbered heading no larger than this one has ended: "Exclusions" does not contain the next "4.".
        while (headingLike && !enclosing.isEmpty() && enclosing.peek().label.isEmpty()
                && enclosing.peek().size <= raw.size()) {
            enclosing.pop();
        }
        open(raw, label, heading, depth, headingLike ? Block.Kind.HEADING : Block.Kind.PARAGRAPH);
    }

    private void openTitled(Raw raw) {
        while (!enclosing.isEmpty() && enclosing.peek().size <= raw.size() + 0.4f) {
            enclosing.pop();
        }
        int depth = enclosing.isEmpty() ? 1 : enclosing.peek().depth + 1;
        open(raw, "", raw.text(), depth, Block.Kind.HEADING);
    }

    private void open(Raw raw, String label, String heading, int depth, Block.Kind kind) {
        String parent = enclosing.isEmpty() ? "" : enclosing.peek().id;
        Open open = new Open("c" + (clauses.size() + 1), label, heading, parent, depth, raw.size(), raw);
        clauses.add(open);
        enclosing.push(open);
        add(raw, kind);
    }

    private void add(Raw raw, Block.Kind kind) {
        if (clauses.isEmpty()) {
            clauses.add(new Open("c1", "", "", "", 0, 0, raw));
        }
        Open open = clauses.getLast();
        open.blocks.add(new Block(blockCount++, raw.span(), raw.text(), kind, open.id, raw.page()));
    }

    /** Short, and set apart from the running text by weight, size or capitals. */
    private boolean headingLike(Raw raw) {
        String text = raw.text().strip();
        if (text.length() > MAX_HEADING || text.codePoints().noneMatch(Character::isLetter)
                || text.matches("(?s).*[.;,।]$") && !text.matches("(?s).*\\b(etc|Ltd)\\.$")) {
            return false;
        }
        boolean larger = raw.size() > bodySize * 1.12f;
        long letters = text.codePoints().filter(Character::isLetter).count();
        boolean capitals = letters > 5 && text.codePoints().noneMatch(Character::isLowerCase)
                && text.codePoints().anyMatch(Character::isUpperCase);
        boolean smaller = raw.size() < bodySize * 0.95f;
        return larger || (raw.bold() || capitals) && !smaller;
    }

    private List<Raw> paragraphs() {
        List<Raw> result = new ArrayList<>();
        List<TextLine> current = new ArrayList<>();
        for (TextLine line : document.lines()) {
            if (line.paragraphStart() && !current.isEmpty()) {
                result.add(raw(current));
                current = new ArrayList<>();
            }
            current.add(line);
        }
        if (!current.isEmpty()) {
            result.add(raw(current));
        }
        return result;
    }

    private Raw raw(List<TextLine> lines) {
        Span span = new Span(lines.getFirst().span().start(), lines.getLast().span().end());
        float size = (float) lines.stream().mapToDouble(TextLine::size).max().orElse(0);
        return new Raw(span, document.slice(span), lines.getFirst().page(), size,
                lines.stream().allMatch(TextLine::bold));
    }

    /** The type size that most characters are set in. */
    private static float bodySize(CanonicalDocument document) {
        List<TextLine> lines = document.lines().stream()
                .sorted((a, b) -> Float.compare(a.size(), b.size())).toList();
        long total = lines.stream().mapToLong(l -> l.text().length()).sum();
        long seen = 0;
        for (TextLine line : lines) {
            seen += line.text().length();
            if (seen * 2 >= total) {
                return line.size();
            }
        }
        return 0;
    }
}
