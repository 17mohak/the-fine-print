package com.thefineprint.platform.canonical;

import java.text.Normalizer;

/**
 * The deterministic clean-up applied both to document text and to quotations before they are compared: Unicode NFC,
 * enumerated presentation ligatures, soft hyphens removed, white space unified. It never folds case, quotation marks,
 * dashes or digits, because those can change what a contract says.
 */
final class TextNormaliser {

    private static final int SOFT_HYPHEN = 0x00AD;

    private TextNormaliser() {
    }

    /** Normalises one word or cluster. The result contains no white space. */
    static String word(String text) {
        StringBuilder out = new StringBuilder(text.length());
        text.codePoints().forEach(cp -> append(out, cp));
        return Normalizer.normalize(out, Normalizer.Form.NFC);
    }

    /** Normalises running text: every run of white space, including line breaks, becomes one space. */
    static String running(String text) {
        StringBuilder out = new StringBuilder(text.length());
        boolean gap = false;
        int length = text.length();
        for (int i = 0; i < length; ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (isSpace(cp)) {
                gap = !out.isEmpty();
            } else {
                if (gap) {
                    out.append(' ');
                    gap = false;
                }
                append(out, cp);
            }
        }
        return Normalizer.normalize(out, Normalizer.Form.NFC);
    }

    private static void append(StringBuilder out, int cp) {
        switch (cp) {
            case SOFT_HYPHEN -> { }
            case 0xFB00 -> out.append("ff");
            case 0xFB01 -> out.append("fi");
            case 0xFB02 -> out.append("fl");
            case 0xFB03 -> out.append("ffi");
            case 0xFB04 -> out.append("ffl");
            case 0xFB05, 0xFB06 -> out.append("st");
            default -> {
                if (!isSpace(cp) && !Character.isISOControl(cp)) {
                    out.appendCodePoint(cp);
                }
            }
        }
    }

    private static boolean isSpace(int cp) {
        return Character.isWhitespace(cp) || Character.isSpaceChar(cp) || cp == 0xFEFF || cp == 0x200B;
    }
}
