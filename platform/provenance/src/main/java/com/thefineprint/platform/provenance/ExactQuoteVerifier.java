package com.thefineprint.platform.provenance;

import com.thefineprint.core.api.spi.QuoteVerifier;
import com.thefineprint.core.api.text.Span;
import java.util.ArrayList;
import java.util.List;

/** Production {@link QuoteVerifier}: the JDK's exact string search, reported in code points. */
public final class ExactQuoteVerifier implements QuoteVerifier {

    @Override
    public List<Span> find(String l1, String normalisedQuote) {
        if (normalisedQuote.isEmpty()) {
            throw new IllegalArgumentException("a quotation must not be empty");
        }
        List<Span> found = new ArrayList<>();
        int quoteLength = normalisedQuote.codePointCount(0, normalisedQuote.length());
        int unit = 0;
        int point = 0;
        for (int at = l1.indexOf(normalisedQuote); at >= 0; at = l1.indexOf(normalisedQuote, at + 1)) {
            boolean insidePair = Character.isLowSurrogate(l1.charAt(at)) && at > 0
                    && Character.isHighSurrogate(l1.charAt(at - 1));
            if (!insidePair) {
                point += l1.codePointCount(unit, at);
                unit = at;
                found.add(new Span(point, point + quoteLength));
            }
        }
        return found;
    }
}
