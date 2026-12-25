package com.thefineprint.core.api.analysis;

import java.util.List;

/** What one domain module proposes for one document. */
public record DomainAnalysis(List<FindingCandidate> candidates, List<MissingTopic> missing) {

    public DomainAnalysis {
        candidates = List.copyOf(candidates);
        missing = List.copyOf(missing);
    }
}
