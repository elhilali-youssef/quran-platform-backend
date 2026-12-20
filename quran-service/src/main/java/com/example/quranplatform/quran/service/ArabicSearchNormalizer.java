package com.example.quranplatform.quran.service;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Produces a derived search-only form of Arabic text.
 * The canonical stored Quran text is never modified by this class.
 */
public final class ArabicSearchNormalizer {
    private ArabicSearchNormalizer() {}

    private static final Pattern MARKS = Pattern.compile("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u08D3-\\u08FF\\u0640]");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    public static String normalizeForSearch(String canonicalText) {
        if (canonicalText == null) return "";
        String n = Normalizer.normalize(canonicalText, Normalizer.Form.NFC);
        n = MARKS.matcher(n).replaceAll("");
        n = n.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا')
             .replace('ى', 'ي').replace('ؤ', 'و').replace('ئ', 'ي').replace('ة', 'ه');
        n = WHITESPACE.matcher(n).replaceAll(" ").trim();
        return n.toLowerCase(java.util.Locale.ROOT);
    }
}
