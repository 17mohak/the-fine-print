package com.thefineprint.core.api.spi;

import com.thefineprint.core.api.analysis.DocumentView;
import com.thefineprint.core.api.analysis.DomainAnalysis;

/**
 * Interprets one kind of document (SYSTEM_DESIGN section 8). Implementations live in {@code platform.domains.*}, do not
 * depend on each other, and work only from the text they are given.
 */
public interface DomainAnalyser {

    /** Stable identifier, for example {@code health-insurance}. */
    String id();

    /** Name shown to the reader, for example "Health insurance policy". */
    String displayName();

    /** How strongly the document looks like this kind, from 0 to 1. */
    double recognise(DocumentView document);

    /** Proposes findings. Called only when the document was recognised. */
    DomainAnalysis analyse(DocumentView document);
}
