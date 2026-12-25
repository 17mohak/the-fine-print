package com.thefineprint.core.api.analysis;

import com.thefineprint.core.api.text.Span;

/**
 * A value read from the text, such as "36 months" or "10%".
 *
 * @param label what the value describes
 * @param span where the value is printed
 * @param text the value exactly as printed
 */
public record ExtractedValue(String label, Span span, String text) {
}
