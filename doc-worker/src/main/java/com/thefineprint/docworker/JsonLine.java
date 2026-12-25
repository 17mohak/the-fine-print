package com.thefineprint.docworker;

import java.util.List;
import java.util.Locale;

/** Writes the worker's small, fixed output format. Hand-written so that the sandbox carries no JSON library. */
final class JsonLine {

    private JsonLine() {
    }

    static String document(int pageCount) {
        return "{\"type\":\"document\",\"pages\":" + pageCount + "}";
    }

    static String error(WorkerFailure.Code code) {
        return "{\"type\":\"error\",\"code\":\"" + code + "\"}";
    }

    static String end() {
        return "{\"type\":\"end\"}";
    }

    static String page(int number, float width, float height, String source, boolean hasImages, List<Word> words) {
        StringBuilder out = new StringBuilder(64 + words.size() * 64);
        out.append("{\"type\":\"page\",\"number\":").append(number)
                .append(",\"width\":").append(number(width))
                .append(",\"height\":").append(number(height))
                .append(",\"source\":\"").append(source)
                .append("\",\"images\":").append(hasImages)
                .append(",\"words\":[");
        for (int i = 0; i < words.size(); i++) {
            Word w = words.get(i);
            if (i > 0) {
                out.append(',');
            }
            out.append('[');
            quote(out, w.text());
            out.append(',').append(number(w.x0())).append(',').append(number(w.y0()))
                    .append(',').append(number(w.x1())).append(',').append(number(w.y1()))
                    .append(',').append(w.breakBefore())
                    .append(',').append(number(w.size()))
                    .append(',').append(w.bold() ? 1 : 0)
                    .append(',').append(number(w.confidence()))
                    .append(']');
        }
        return out.append("]}").toString();
    }

    private static String number(float value) {
        return Float.isFinite(value) ? String.format(Locale.ROOT, "%.2f", value) : "0";
    }

    static void quote(StringBuilder out, String text) {
        out.append('"');
        text.codePoints().forEach(cp -> {
            if (cp == '"' || cp == '\\') {
                out.append('\\').append((char) cp);
            } else if (cp < 0x20 || cp == 0x7F || cp == 0x2028 || cp == 0x2029) {
                out.append(String.format(Locale.ROOT, "\\u%04x", cp));
            } else if (cp >= 0xD800 && cp <= 0xDFFF) {
                out.append('\uFFFD'); // a lone surrogate is not text
            } else {
                out.appendCodePoint(cp);
            }
        });
        out.append('"');
    }
}
