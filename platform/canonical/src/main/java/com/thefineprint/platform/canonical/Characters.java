package com.thefineprint.platform.canonical;

import com.ibm.icu.text.BreakIterator;
import com.ibm.icu.util.ULocale;
import java.util.BitSet;

/** Character and word boundaries. Uses ICU because the JDK does not keep Indic conjuncts together (SYSTEM_DESIGN 2.1). */
final class Characters {

    private Characters() {
    }

    /** Positions, in code points, at which a user-perceived character starts, plus the end of the text. */
    static BitSet boundaries(String text) {
        BreakIterator iterator = BreakIterator.getCharacterInstance(ULocale.ROOT);
        iterator.setText(text);
        BitSet positions = new BitSet();
        int unit = 0;
        int point = 0;
        for (int next = iterator.first(); next != BreakIterator.DONE; next = iterator.next()) {
            point += text.codePointCount(unit, next);
            unit = next;
            positions.set(point);
        }
        return positions;
    }

    /** Whether the position falls inside a word, or inside a number such as 15,000 or 1.5. */
    static boolean insideWord(int[] text, int position) {
        int before = text[position - 1];
        int after = text[position];
        if (wordPart(before) && wordPart(after)) {
            return true;
        }
        boolean separatorAfter = separator(after) && Character.isDigit(before)
                && position + 1 < text.length && Character.isDigit(text[position + 1]);
        boolean separatorBefore = separator(before) && Character.isDigit(after)
                && position >= 2 && Character.isDigit(text[position - 2]);
        return separatorAfter || separatorBefore;
    }

    private static boolean separator(int cp) {
        return cp == ',' || cp == '.';
    }

    private static boolean wordPart(int cp) {
        int type = Character.getType(cp);
        return Character.isLetterOrDigit(cp) || type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK || type == Character.ENCLOSING_MARK;
    }
}
