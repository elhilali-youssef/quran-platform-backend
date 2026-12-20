package com.example.quranplatform.quran.provider;

import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adapter for the KFGQPC "Uthmanic Warsh" developer JSON file (warshData_v2-1.json format).
 *
 * The source JSON contains exact ayah text, surah/ayah numbers, juz, page (possibly a range for
 * ayahs spanning two pages) and line_start/line_end. It does not contain pixel coordinates or page
 * images; line-based normalized regions are derived deterministically from the line metadata and
 * the known 15-line page geometry is recorded in MushafPage.coordinateSpace.
 *
 * Importing data through this adapter is not a grant of redistribution rights. The license and
 * attribution supplied by the administrator are stored with the dataset and must be verified.
 */
@Component
public class KfgqpcWarshJsonProvider implements QuranDataProvider {
    public static final String KEY = "kfgqpc-warsh-json";
    private static final int LINES_PER_PAGE = 15;
    private static final Pattern PAGE_NUMBER = Pattern.compile("\\d+");
    private final ObjectMapper objectMapper;

    public KfgqpcWarshJsonProvider(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String providerKey() { return KEY; }

    @Override
    public DatasetPayload parse(InputStream inputStream, ImportMetadata metadata) throws IOException {
        JsonNode root;
        try {
            root = objectMapper.readTree(inputStream);
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dataset is not valid JSON.");
        }
        if (root == null || !root.isArray()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "KFGQPC Warsh JSON dataset must be a JSON array.");
        }
        List<AyahData> ayahs = new ArrayList<>();
        Map<Integer, SurahAccumulator> surahs = new TreeMap<>();
        Map<Integer, PageData> pages = new TreeMap<>();
        List<RegionData> regions = new ArrayList<>();

        for (JsonNode row : root) {
            int surahNo = requireInt(row, "sura_no");
            int ayahNo = requireInt(row, "aya_no");
            JsonNode textNode = row.get("aya_text");
            if (textNode == null || !textNode.isTextual()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dataset row is missing aya_text.");
            }
            // Preserve text exactly as supplied by the source. Never trim, normalize or re-order characters.
            String text = textNode.asText();
            String pageValue = row.hasNonNull("page") ? row.get("page").asText() : "";
            List<Integer> pageNumbers = parsePages(pageValue);
            if (pageNumbers.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dataset row has no valid page: " + surahNo + ":" + ayahNo);
            }
            int pageStart = pageNumbers.get(0);
            int pageEnd = pageNumbers.get(pageNumbers.size() - 1);
            Integer juz = row.hasNonNull("jozz") ? row.get("jozz").asInt() : null;
            Integer lineStart = row.hasNonNull("line_start") ? row.get("line_start").asInt() : null;
            Integer lineEnd = row.hasNonNull("line_end") ? row.get("line_end").asInt() : null;
            Map<String, Object> sourceMeta = new LinkedHashMap<>();
            if (row.has("id")) sourceMeta.put("sourceId", row.get("id").asLong());
            if (row.has("sura_name_ar")) sourceMeta.put("sourceSurahNameAr", row.get("sura_name_ar").asText());
            if (row.has("sura_name_en")) sourceMeta.put("sourceSurahNameEn", row.get("sura_name_en").asText());

            ayahs.add(new AyahData(surahNo, ayahNo, text, juz, pageStart, pageEnd, lineStart, lineEnd, sourceMeta));

            String nameAr = row.hasNonNull("sura_name_ar") ? row.get("sura_name_ar").asText() : "";
            String nameEn = row.hasNonNull("sura_name_en") ? row.get("sura_name_en").asText() : "";
            surahs.computeIfAbsent(surahNo, n -> new SurahAccumulator(n, nameAr, nameEn)).increment();

            for (int p = pageStart; p <= pageEnd; p++) {
                pages.computeIfAbsent(p, pn -> new PageData(pn, null, null, null, "NORMALIZED_LINES_15"));
            }
            for (int pageNumber : pageNumbers) {
                int ls = lineStart == null ? 1 : lineStart;
                int le = lineEnd == null ? LINES_PER_PAGE : lineEnd;
                if (pageNumbers.size() > 1) {
                    if (pageNumber == pageStart) le = LINES_PER_PAGE;
                    else if (pageNumber == pageEnd) { ls = 1; le = lineEnd == null ? LINES_PER_PAGE : lineEnd; }
                }
                double y = (Math.min(14, Math.max(0, ls - 1))) / (double) LINES_PER_PAGE;
                double height = (Math.min(15, Math.max(1, le - ls + 1))) / (double) LINES_PER_PAGE;
                regions.add(new RegionData(surahNo, ayahNo, pageNumber, 0, 0.0, y, 1.0, height, true, ls));
            }
        }
        // Regions may span multiple pages for the same ayah; ensure unique region_index per ayah/page.
        Map<String, Integer> regionCounters = new LinkedHashMap<>();
        List<RegionData> normalizedRegions = new ArrayList<>();
        for (RegionData r : regions) {
            String key = r.surahNumber() + ":" + r.ayahNumber() + ":" + r.pageNumber();
            int idx = regionCounters.merge(key, 1, Integer::sum) - 1;
            normalizedRegions.add(new RegionData(r.surahNumber(), r.ayahNumber(), r.pageNumber(), idx, r.x(), r.y(), r.width(), r.height(), r.normalized(), r.lineIndex()));
        }
        List<SurahData> surahData = surahs.values().stream()
                .map(s -> new SurahData(s.number, s.nameAr, s.nameEn, s.count, Map.of())).toList();
        return new DatasetPayload("kfgqpc_uthmanic_warsh_json", false, surahData, ayahs,
                new ArrayList<>(pages.values()), normalizedRegions);
    }

    private int requireInt(JsonNode row, String field) {
        if (!row.hasNonNull(field) || !row.get(field).canConvertToInt()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dataset row is missing valid integer field " + field + ".");
        }
        return row.get(field).asInt();
    }

    private List<Integer> parsePages(String value) {
        Matcher m = PAGE_NUMBER.matcher(value);
        List<Integer> result = new ArrayList<>();
        while (m.find()) result.add(Integer.parseInt(m.group()));
        return result;
    }

    private static class SurahAccumulator {
        final int number; final String nameAr; final String nameEn; int count;
        SurahAccumulator(int number, String nameAr, String nameEn) { this.number = number; this.nameAr = nameAr; this.nameEn = nameEn; }
        void increment() { count++; }
    }
}
