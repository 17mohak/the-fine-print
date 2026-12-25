package com.thefineprint.platform.domains.insurance;

import com.thefineprint.core.api.document.ExtractedDocument;
import com.thefineprint.core.api.document.ExtractedPage;
import com.thefineprint.core.api.document.PageWord;
import com.thefineprint.core.api.document.TextSource;
import com.thefineprint.platform.canonical.CanonicalDocument;
import com.thefineprint.platform.canonical.Canonicaliser;
import java.util.ArrayList;
import java.util.List;

/** Lays out a small document: "# " starts a large heading, "* " a bold line, a blank line a gap, "---" a new page. */
final class Paper {

    private Paper() {
    }

    static CanonicalDocument print(String text) {
        List<ExtractedPage> pages = new ArrayList<>();
        for (String page : text.split("(?m)^---$")) {
            List<PageWord> words = new ArrayList<>();
            float y = 50;
            for (String line : page.strip().split("\n", -1)) {
                boolean large = line.startsWith("# ");
                boolean bold = large || line.startsWith("* ");
                float size = large ? 16 : 10;
                float x = 40;
                int breakBefore = 1;
                for (String word : (bold ? line.substring(2) : line).split(" ")) {
                    if (!word.isEmpty()) {
                        float width = word.length() * size / 2;
                        words.add(new PageWord(word, x, y, x + width, y + size, breakBefore, size, bold, 1f));
                        x += width + 3;
                        breakBefore = 0;
                    }
                }
                y += size + (line.isEmpty() ? 6 : 2);
            }
            pages.add(new ExtractedPage(pages.size() + 1, 595, 842, TextSource.TEXT_LAYER, false, words));
        }
        return Canonicaliser.canonicalise(new ExtractedDocument(pages));
    }
}
