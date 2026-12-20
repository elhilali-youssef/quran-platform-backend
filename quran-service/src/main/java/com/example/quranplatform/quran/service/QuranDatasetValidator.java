package com.example.quranplatform.quran.service;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.quran.dto.ValidationReport;
import com.example.quranplatform.quran.provider.QuranDataProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

@Component
public class QuranDatasetValidator {
    private final AppProperties properties;

    public QuranDatasetValidator(AppProperties properties) {
        this.properties = properties;
    }

    public ValidationReport validate(QuranDataProvider.ImportMetadata metadata, QuranDataProvider.DatasetPayload payload,
                                     String checksumSha256, String riwayahCode) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (metadata == null) {
            errors.add("Import metadata is missing.");
            return new ValidationReport(false, errors, warnings, Map.of());
        }
        requireText(errors, metadata.sourceName(), "sourceName");
        requireText(errors, metadata.versionLabel(), "versionLabel");
        requireText(errors, metadata.licenseName(), "licenseName");
        requireText(errors, metadata.attribution(), "attribution");
        requireText(errors, checksumSha256, "checksumSha256");
        if (payload == null) {
            errors.add("Parsed dataset payload is missing.");
            return new ValidationReport(false, errors, warnings, Map.of());
        }
        boolean warshReal = "WARSH".equalsIgnoreCase(riwayahCode) && !payload.synthetic();
        List<QuranDataProvider.SurahData> surahs = payload.surahs() == null ? List.of() : payload.surahs();
        List<QuranDataProvider.AyahData> ayahs = payload.ayahs() == null ? List.of() : payload.ayahs();
        List<QuranDataProvider.PageData> pages = payload.pages() == null ? List.of() : payload.pages();
        List<QuranDataProvider.RegionData> regions = payload.regions() == null ? List.of() : payload.regions();

        if (payload.synthetic()) warnings.add("Dataset is marked synthetic and is not Quran content.");
        if (surahs.isEmpty()) errors.add("Dataset contains no surahs.");
        if (ayahs.isEmpty()) errors.add("Dataset contains no ayahs.");
        if (pages.isEmpty()) errors.add("Dataset contains no pages.");

        Map<Integer, QuranDataProvider.SurahData> surahByNo = new HashMap<>();
        for (var s : surahs) {
            if (s.number() < 1 || s.number() > 114) errors.add("Invalid surah number: " + s.number());
            if (surahByNo.putIfAbsent(s.number(), s) != null) errors.add("Duplicate surah number: " + s.number());
            if (s.nameAr() == null || s.nameAr().isBlank()) errors.add("Surah " + s.number() + " has no Arabic name.");
        }
        if (warshReal) {
            if (surahs.size() != 114) errors.add("Expected 114 surahs for Warsh, found " + surahs.size() + ".");
            for (int n = 1; n <= 114; n++) if (!surahByNo.containsKey(n)) errors.add("Missing surah " + n + ".");
            if (payload.ayahs() != null && ayahs.size() != properties.getQuran().getExpectedWarshAyahs()) {
                errors.add("Expected " + properties.getQuran().getExpectedWarshAyahs() + " ayahs for Warsh, found " + ayahs.size() + ".");
            }
            if (pages.size() != properties.getQuran().getExpectedMushafPages()) {
                errors.add("Expected " + properties.getQuran().getExpectedMushafPages() + " pages, found " + pages.size() + ".");
            }
        } else {
            for (int n = 1; n <= surahs.size(); n++) {
                if (!surahByNo.containsKey(n)) { errors.add("Surah numbering is not contiguous from 1; missing " + n + "."); break; }
            }
        }
        if (metadata.declaredTotalAyahs() != null && !metadata.declaredTotalAyahs().isBlank()) {
            try {
                int declared = Integer.parseInt(metadata.declaredTotalAyahs());
                if (declared != ayahs.size()) errors.add("Declared total ayah count " + declared + " does not match parsed count " + ayahs.size() + ".");
            } catch (NumberFormatException e) {
                errors.add("declaredTotalAyahs is not an integer.");
            }
        }

        Set<String> ayahKeys = new HashSet<>();
        Map<Integer, Map<Integer, QuranDataProvider.AyahData>> ayahsBySurah = new HashMap<>();
        Map<String, QuranDataProvider.AyahData> ayahByKey = new HashMap<>();
        Map<Integer, Set<Integer>> pagesForAyah = new HashMap<>();
        for (var a : ayahs) {
            String key = a.surahNumber() + ":" + a.ayahNumber();
            if (a.surahNumber() < 1 || a.ayahNumber() < 1) errors.add("Invalid ayah reference " + key + ".");
            if (!ayahKeys.add(key)) errors.add("Duplicate ayah reference " + key + ".");
            if (!surahByNo.containsKey(a.surahNumber())) errors.add("Ayah " + key + " references unknown surah.");
            if (a.text() == null || a.text().isEmpty()) errors.add("Ayah " + key + " has empty canonical text.");
            if (a.pageStart() == null || a.pageStart() < 1) errors.add("Ayah " + key + " has invalid pageStart.");
            if (a.pageEnd() != null && a.pageStart() != null && a.pageEnd() < a.pageStart()) errors.add("Ayah " + key + " has pageEnd before pageStart.");
            ayahsBySurah.computeIfAbsent(a.surahNumber(), k -> new LinkedHashMap<>()).put(a.ayahNumber(), a);
            ayahByKey.put(key, a);
            pagesForAyah.putIfAbsent(ayahsBySurah.size() * 100000 + a.surahNumber() * 1000 + a.ayahNumber(), new HashSet<>());
        }
        Map<String, Set<Integer>> regionPagesByAyah = new HashMap<>();

        for (var s : surahs) {
            var map = ayahsBySurah.getOrDefault(s.number(), Map.of());
            if (map.size() != s.ayahCount()) {
                errors.add("Surah " + s.number() + " declares " + s.ayahCount() + " ayahs but contains " + map.size() + ".");
            }
            for (int i = 1; i <= map.size(); i++) {
                if (!map.containsKey(i)) { errors.add("Surah " + s.number() + " ayah numbering is not contiguous at " + i + "."); break; }
            }
        }
        if (warshReal) {
            int total = ayahsBySurah.values().stream().mapToInt(Map::size).sum();
            if (total != properties.getQuran().getExpectedWarshAyahs()) {
                errors.add("Total counted ayahs " + total + " does not equal expected " + properties.getQuran().getExpectedWarshAyahs() + ".");
            }
        }

        Map<Integer, QuranDataProvider.PageData> pageByNo = new HashMap<>();
        for (var p : pages) {
            if (p.pageNumber() < 1) errors.add("Invalid page number " + p.pageNumber() + ".");
            if (pageByNo.putIfAbsent(p.pageNumber(), p) != null) errors.add("Duplicate page " + p.pageNumber() + ".");
        }
        if (!pages.isEmpty()) {
            int max = pages.stream().mapToInt(QuranDataProvider.PageData::pageNumber).max().orElse(0);
            for (int i = 1; i <= max; i++) if (!pageByNo.containsKey(i)) { errors.add("Page numbering is not contiguous; missing page " + i + "."); break; }
            if (warshReal && max != properties.getQuran().getExpectedMushafPages()) errors.add("Max page " + max + " does not equal expected 604.");
        }

        Set<String> regionKeys = new HashSet<>();
        for (var r : regions) {
            String ayahKey = r.surahNumber() + ":" + r.ayahNumber();
            var ayah = ayahByKey.get(ayahKey);
            if (ayah == null) { errors.add("Region references unknown ayah " + ayahKey + "."); continue; }
            if (!pageByNo.containsKey(r.pageNumber())) errors.add("Region for " + ayahKey + " references unknown page " + r.pageNumber() + ".");
            if (!regionKeys.add(ayahKey + ":" + r.pageNumber() + ":" + r.regionIndex())) errors.add("Duplicate region index for " + ayahKey + " on page " + r.pageNumber() + ".");
            if (!Double.isFinite(r.x()) || !Double.isFinite(r.y()) || !Double.isFinite(r.width()) || !Double.isFinite(r.height())
                    || r.width() <= 0 || r.height() <= 0) errors.add("Invalid region dimensions for " + ayahKey + ".");
            if (r.normalized()) {
                double eps = 1e-6;
                if (r.x() < -eps || r.y() < -eps || r.x() + r.width() > 1 + eps || r.y() + r.height() > 1 + eps) {
                    errors.add("Normalized region out of bounds for " + ayahKey + " on page " + r.pageNumber() + ".");
                }
            }
            if (ayah.pageStart() != null && ayah.pageEnd() != null && (r.pageNumber() < ayah.pageStart() || r.pageNumber() > ayah.pageEnd())) {
                errors.add("Region page " + r.pageNumber() + " is outside declared page range for " + ayahKey + ".");
            }
            regionPagesByAyah.computeIfAbsent(ayahKey, k -> new TreeSet<>()).add(r.pageNumber());
        }
        for (var a : ayahs) {
            String key = a.surahNumber() + ":" + a.ayahNumber();
            Set<Integer> rp = regionPagesByAyah.getOrDefault(key, Set.of());
            if (rp.isEmpty()) { errors.add("Ayah " + key + " has no page region."); continue; }
            if (a.pageStart() != null && !rp.contains(a.pageStart())) errors.add("Ayah " + key + " is missing a region on its first page " + a.pageStart() + ".");
            if (a.pageEnd() != null && a.pageEnd() > a.pageStart() && !rp.contains(a.pageEnd())) errors.add("Ayah " + key + " spans pages but is missing a region on its last page " + a.pageEnd() + ".");
        }
        if (!payload.synthetic() && pageByNo.values().stream().anyMatch(p -> p.coordinateSpace() != null && p.coordinateSpace().startsWith("NORMALIZED_LINES"))) {
            warnings.add("Source has line-based regions only; page-region coordinates are normalized line approximations until verified pixel mappings are supplied.");
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("surahs", surahs.size());
        stats.put("ayahs", ayahs.size());
        stats.put("pages", pages.size());
        stats.put("regions", regions.size());
        stats.put("checksumSha256", checksumSha256);
        stats.put("synthetic", payload.synthetic());
        stats.put("riwayahCode", riwayahCode);
        return new ValidationReport(errors.isEmpty(), List.copyOf(errors), List.copyOf(warnings), stats);
    }

    private void requireText(List<String> errors, String value, String field) {
        if (value == null || value.isBlank()) errors.add(field + " is required for dataset provenance.");
    }
}
