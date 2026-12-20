package com.example.quranplatform.common.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight Arabic contextual shaper for server-side image rendering (not a full bidi engine).
 * Produces presentation-form glyphs and a visual left-to-right string suitable for Java2D drawString
 * with a Unicode font that includes Arabic Presentation Forms (e.g. Noto Naskh Arabic, DejaVu Sans).
 */
public final class ArabicTextShaper {
    private ArabicTextShaper() {}

    private static final Map<Character, char[]> FORMS = new HashMap<>();
    static {
        FORMS.put('\u0621', new char[]{'\uFE80'});
        FORMS.put('\u0622', new char[]{'\uFE81', '\uFE82'});
        FORMS.put('\u0623', new char[]{'\uFE83', '\uFE84'});
        FORMS.put('\u0624', new char[]{'\uFE85', '\uFE86'});
        FORMS.put('\u0625', new char[]{'\uFE87', '\uFE88'});
        FORMS.put('\u0626', new char[]{'\uFE89', '\uFE8A', '\uFE8B', '\uFE8C'});
        FORMS.put('\u0627', new char[]{'\uFE8D', '\uFE8E'});
        FORMS.put('\u0628', new char[]{'\uFE8F', '\uFE90', '\uFE91', '\uFE92'});
        FORMS.put('\u0629', new char[]{'\uFE93', '\uFE94'});
        FORMS.put('\u062A', new char[]{'\uFE95', '\uFE96', '\uFE97', '\uFE98'});
        FORMS.put('\u062B', new char[]{'\uFE99', '\uFE9A', '\uFE9B', '\uFE9C'});
        FORMS.put('\u062C', new char[]{'\uFE9D', '\uFE9E', '\uFE9F', '\uFEA0'});
        FORMS.put('\u062D', new char[]{'\uFEA1', '\uFEA2', '\uFEA3', '\uFEA4'});
        FORMS.put('\u062E', new char[]{'\uFEA5', '\uFEA6', '\uFEA7', '\uFEA8'});
        FORMS.put('\u062F', new char[]{'\uFEA9', '\uFEAA'});
        FORMS.put('\u0630', new char[]{'\uFEAB', '\uFEAC'});
        FORMS.put('\u0631', new char[]{'\uFEAD', '\uFEAE'});
        FORMS.put('\u0632', new char[]{'\uFEAF', '\uFEB0'});
        FORMS.put('\u0633', new char[]{'\uFEB1', '\uFEB2', '\uFEB3', '\uFEB4'});
        FORMS.put('\u0634', new char[]{'\uFEB5', '\uFEB6', '\uFEB7', '\uFEB8'});
        FORMS.put('\u0635', new char[]{'\uFEB9', '\uFEBA', '\uFEBB', '\uFEBC'});
        FORMS.put('\u0636', new char[]{'\uFEBD', '\uFEBE', '\uFEBF', '\uFEC0'});
        FORMS.put('\u0637', new char[]{'\uFEC1', '\uFEC2', '\uFEC3', '\uFEC4'});
        FORMS.put('\u0638', new char[]{'\uFEC5', '\uFEC6', '\uFEC7', '\uFEC8'});
        FORMS.put('\u0639', new char[]{'\uFEC9', '\uFECA', '\uFECB', '\uFECC'});
        FORMS.put('\u063A', new char[]{'\uFECD', '\uFECE', '\uFECF', '\uFED0'});
        FORMS.put('\u0641', new char[]{'\uFED1', '\uFED2', '\uFED3', '\uFED4'});
        FORMS.put('\u0642', new char[]{'\uFED5', '\uFED6', '\uFED7', '\uFED8'});
        FORMS.put('\u0643', new char[]{'\uFED9', '\uFEDA', '\uFEDB', '\uFEDC'});
        FORMS.put('\u0644', new char[]{'\uFEDD', '\uFEDE', '\uFEDF', '\uFEE0'});
        FORMS.put('\u0645', new char[]{'\uFEE1', '\uFEE2', '\uFEE3', '\uFEE4'});
        FORMS.put('\u0646', new char[]{'\uFEE5', '\uFEE6', '\uFEE7', '\uFEE8'});
        FORMS.put('\u0647', new char[]{'\uFEE9', '\uFEEA', '\uFEEB', '\uFEEC'});
        FORMS.put('\u0648', new char[]{'\uFEED', '\uFEEE'});
        FORMS.put('\u0649', new char[]{'\uFEEF', '\uFEF0'});
        FORMS.put('\u064A', new char[]{'\uFEF1', '\uFEF2', '\uFEF3', '\uFEF4'});
    }
    private static final char[] LAM_ALEF_ISOLATED = {'\uFEFB', '\uFEF5', '\uFEF7', '\uFEF9'};
    private static final char[] LAM_ALEF_FINAL = {'\uFEFC', '\uFEF6', '\uFEF8', '\uFEFA'};

    public static boolean isArabic(char c) { return (c >= '\u0600' && c <= '\u06FF'); }
    public static boolean isDiacritic(char c) { return (c >= '\u064B' && c <= '\u065F') || c == '\u0670' || c == '\u0640'; }

    private static boolean joinsForward(char c) {
        if (c == '\u0644') return true;
        char[] f = FORMS.get(c);
        return f != null && f.length == 4;
    }
    private static boolean joinsBackward(char c) {
        char[] f = FORMS.get(c);
        return f != null && f.length >= 2;
    }

    /** Returns a visual-order string for Java2D drawString. */
    public static String shape(String input) {
        if (input == null || input.isEmpty()) return "";
        boolean hasArabic = false;
        for (int i = 0; i < input.length(); i++) if (isArabic(input.charAt(i))) { hasArabic = true; break; }
        if (!hasArabic) return input;
        List<String> visualRuns = new ArrayList<>();
        int i = 0;
        while (i < input.length()) {
            boolean arabic = isArabic(input.charAt(i)) || input.charAt(i) == ' ';
            int start = i;
            while (i < input.length()) {
                char c = input.charAt(i);
                boolean a = isArabic(c);
                if (a != arabic) {
                    if (c == ' ' && !arabic) { i++; continue; }
                    break;
                }
                i++;
            }
            String run = input.substring(start, i);
            if (arabic) visualRuns.add(shapeArabicRun(run));
            else visualRuns.add(run);
        }
        StringBuilder out = new StringBuilder();
        for (int r = visualRuns.size() - 1; r >= 0; r--) out.append(visualRuns.get(r));
        return out.toString();
    }

    private static String shapeArabicRun(String run) {
        char[] chars = run.toCharArray();
        List<String> clusters = new ArrayList<>();
        int i = 0;
        while (i < chars.length) {
            char c = chars[i];
            if (isDiacritic(c)) { // standalone diacritic
                clusters.add(String.valueOf(c));
                i++;
                continue;
            }
            if (!isArabic(c)) {
                clusters.add(String.valueOf(c));
                i++;
                continue;
            }
            char prevBase = previousBase(chars, i);
            boolean prevJoins = prevBase != 0 && joinsForward(prevBase);
            char next = nextBase(chars, i);
            boolean nextJoins = next != 0 && joinsBackward(next);
            char shaped;
            int consumed = 1;
            if (c == '\u0644' && next == '\u0627') {
                int idx = 0;
                shaped = prevJoins ? LAM_ALEF_FINAL[idx] : LAM_ALEF_ISOLATED[idx];
                consumed = 2;
            } else if (c == '\u0644' && (next == '\u0623' || next == '\u0625' || next == '\u0622')) {
                int idx = next == '\u0623' ? 1 : next == '\u0625' ? 2 : 3;
                shaped = prevJoins ? LAM_ALEF_FINAL[idx] : LAM_ALEF_ISOLATED[idx];
                consumed = 2;
            } else {
                char[] f = FORMS.get(c);
                if (f == null) shaped = c;
                else if (f.length == 1) shaped = f[0];
                else if (prevJoins && nextJoins && f.length == 4) shaped = f[3];
                else if (prevJoins && f.length >= 2) shaped = f[1];
                else if (nextJoins && f.length == 4) shaped = f[2];
                else shaped = f[0];
            }
            StringBuilder cluster = new StringBuilder();
            cluster.append(shaped);
            int j = i + consumed;
            while (j < chars.length && isDiacritic(chars[j]) && chars[j] != '\u0640') { cluster.append(chars[j]); j++; }
            clusters.add(cluster.toString());
            i = j;
        }
        StringBuilder out = new StringBuilder();
        for (int c = clusters.size() - 1; c >= 0; c--) out.append(clusters.get(c));
        return out.toString();
    }

    private static char previousBase(char[] chars, int index) {
        int j = index - 1;
        while (j >= 0 && isDiacritic(chars[j])) j--;
        return j >= 0 ? chars[j] : 0;
    }
    private static char nextBase(char[] chars, int index) {
        int j = index + 1;
        while (j < chars.length && isDiacritic(chars[j])) j++;
        return j < chars.length ? chars[j] : 0;
    }
}
