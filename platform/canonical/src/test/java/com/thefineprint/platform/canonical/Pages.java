package com.thefineprint.platform.canonical;

import com.thefineprint.core.api.document.ExtractedDocument;
import com.thefineprint.core.api.document.ExtractedPage;
import com.thefineprint.core.api.document.PageWord;
import com.thefineprint.core.api.document.TextSource;
import java.util.ArrayList;
import java.util.List;

/** Builds small documents: each argument is a page, each line of it a printed line, "|" separates raw words. */
final class Pages {

    private Pages() {
    }

    static ExtractedDocument of(String... pages) {
        List<ExtractedPage> result = new ArrayList<>();
        for (String page : pages) {
            List<PageWord> words = new ArrayList<>();
            float y = 50;
            for (String line : page.split("\n", -1)) {
                float x = 40;
                int breakBefore = 1;
                for (String word : line.split("[ |]")) {
                    if (!word.isEmpty()) {
                        float width = word.length() * 5f;
                        words.add(new PageWord(word, x, y, x + width, y + 10, breakBefore, 10, false, 1f));
                        x += width + 3;
                        breakBefore = 0;
                    }
                }
                y += line.isEmpty() ? 14 : 12;
            }
            result.add(new ExtractedPage(result.size() + 1, 595, 842, TextSource.TEXT_LAYER, false, words));
        }
        return new ExtractedDocument(result);
    }

    static CanonicalDocument canonical(String... pages) {
        return Canonicaliser.canonicalise(of(pages));
    }
}
