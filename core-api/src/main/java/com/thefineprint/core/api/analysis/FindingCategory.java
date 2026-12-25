package com.thefineprint.core.api.analysis;

/** What a finding is about. The order is the order in which a reader sees the groups. */
public enum FindingCategory {
    COVERAGE("What is covered"),
    WAITING_PERIOD("Waiting periods"),
    EXCLUSION("What is not covered"),
    FINANCIAL_LIMIT("Limits and your share of the cost"),
    DEFINITION("Definitions that change the meaning"),
    OBLIGATION("What you must do"),
    DEADLINE("Time limits"),
    RENEWAL("Renewal and continuity"),
    CANCELLATION("Cancellation and refunds"),
    DISPUTE("Complaints and disputes"),
    AMBIGUITY("Wording that leaves room for judgement");

    private final String title;

    FindingCategory(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
