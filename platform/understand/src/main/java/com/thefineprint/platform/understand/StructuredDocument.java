package com.thefineprint.platform.understand;

import com.thefineprint.core.api.analysis.Block;
import com.thefineprint.core.api.analysis.Clause;
import com.thefineprint.core.api.analysis.DocumentView;
import com.thefineprint.platform.canonical.CanonicalDocument;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** A document divided into clauses. */
public final class StructuredDocument implements DocumentView {

    private final CanonicalDocument canonical;
    private final String title;
    private final List<Clause> clauses;
    private final Map<String, Clause> byId;

    StructuredDocument(CanonicalDocument canonical, String title, List<Clause> clauses) {
        this.canonical = canonical;
        this.title = title;
        this.clauses = List.copyOf(clauses);
        this.byId = clauses.stream().collect(
                Collectors.toMap(Clause::id, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }

    public CanonicalDocument canonical() {
        return canonical;
    }

    /** The largest heading at the start of the document, or empty. */
    public String title() {
        return title;
    }

    @Override
    public String text() {
        return canonical.text();
    }

    @Override
    public List<Clause> clauses() {
        return clauses;
    }

    @Override
    public Optional<Clause> clause(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public List<String> headingPath(String clauseId) {
        List<String> path = new ArrayList<>();
        Clause clause = byId.get(clauseId);
        while (clause != null) {
            if (!clause.title().isEmpty()) {
                path.addFirst(clause.title());
            }
            clause = byId.get(clause.parentId());
        }
        return path;
    }

    /** The one clause printed with this number; empty when there is none, or more than one. */
    Optional<Clause> uniqueLabel(String label) {
        List<Clause> found = clauses.stream().filter(c -> c.label().equalsIgnoreCase(label)).limit(2).toList();
        return found.size() == 1 ? Optional.of(found.getFirst()) : Optional.empty();
    }

    List<Block> blocks() {
        return clauses.stream().flatMap(c -> c.blocks().stream()).toList();
    }
}
