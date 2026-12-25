package com.thefineprint.core.api.text;

import java.util.regex.Pattern;

/** How amounts, percentages, periods and dates are printed in Indian documents, in English and Hindi. */
public final class PrintedValues {

    private static final String NUMBER_WORD = "(?:one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve"
            + "|thirteen|fourteen|fifteen|sixteen|seventeen|eighteen|nineteen|twenty|thirty|forty|fifty|sixty|seventy"
            + "|eighty|ninety|hundred)";
    private static final String NUMBER_WORDS =
            "(?i:" + NUMBER_WORD + "(?:[ -](?:and )?" + NUMBER_WORD + "){0,3})";
    private static final String COUNT = "(?:(?:" + NUMBER_WORDS + "|[\\u0900-\\u097F]+)\\s*\\(\\s*\\d{1,4}\\s*\\)"
            + "|\\d{1,4}|" + NUMBER_WORDS + ")";
    private static final String SCALE = "(?i:lakhs?|lacs?|crores?|लाख|करोड़)(?!\\p{L})";
    private static final String MONTH = "(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|June?|July?"
            + "|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)";

    /** "Rs. 1,50,000", "₹5 lakh", "INR 2000/-", "10 lakhs". */
    public static final Pattern AMOUNT = Pattern.compile(
            "(?:\\b(?i:Rs)\\.?|₹|\\bINR|रु\\.?)\\s?\\d[\\d,]*(?:\\.\\d+)?(?:\\s?" + SCALE + ")?(?:/-)?"
            + "|(?<![\\d.,])\\d[\\d,]*(?:\\.\\d+)?\\s" + SCALE);

    /** "20%", "1.5 per cent". */
    public static final Pattern PERCENTAGE =
            Pattern.compile("(?<![\\d.,])\\d{1,3}(?:\\.\\d+)?\\s?(?:%|(?i:per\\s?cent)\\b)");

    /** "thirty-six (36) months", "24 consecutive hours", "36 महीने". */
    public static final Pattern PERIOD = Pattern.compile("(?<![\\p{L}\\p{M}\\d.,-])" + COUNT
            + "\\s+(?:(?i:consecutive|continuous|calendar|working|business|completed|in-?patient|care)\\s+){0,3}"
            + "(?:(?i:hours?|days?|weeks?|months?|years?)\\b"
            + "|(?:घंटे|घंटों|दिनों|दिन|सप्ताह|महीनों|महीने|माह|वर्षों|वर्ष|साल)(?![\\p{L}\\p{M}]))");

    /** "1 April 2026", "April 1, 2026", "01/04/2026" (day first). */
    public static final Pattern DATE = Pattern.compile("\\b\\d{1,2}(?:st|nd|rd|th)?\\s+" + MONTH + ",?\\s+\\d{4}\\b"
            + "|\\b" + MONTH + "\\s+\\d{1,2},\\s+\\d{4}\\b"
            + "|\\b(?:0?[1-9]|[12]\\d|3[01])[/.-](?:0?[1-9]|1[0-2])[/.-](?:19|20)\\d{2}\\b");

    private PrintedValues() {
    }
}
