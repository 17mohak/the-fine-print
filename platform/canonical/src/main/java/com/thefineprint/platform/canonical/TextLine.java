package com.thefineprint.platform.canonical;

import com.thefineprint.core.api.text.Span;

/**
 * One printed line within the canonical text.
 *
 * @param paragraphStart whether a new paragraph begins here
 */
public record TextLine(Span span, String text, int page, float size, boolean bold, boolean paragraphStart) {
}
