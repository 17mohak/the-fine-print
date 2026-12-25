package com.thefineprint.platform.understand;

import com.thefineprint.core.api.text.Span;

/** An amount, percentage, period or date exactly as printed. */
public record KeyValue(Kind kind, String text, Span span, String clauseId) {

    /** What sort of value it is. */
    public enum Kind {
        AMOUNT,
        PERCENTAGE,
        PERIOD,
        DATE
    }
}
