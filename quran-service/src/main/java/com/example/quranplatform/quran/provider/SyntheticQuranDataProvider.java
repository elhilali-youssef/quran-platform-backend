package com.example.quranplatform.quran.provider;

import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Non-Quran synthetic fixture for tests and integration wiring only.
 * Its records explicitly state that they are not Quran text and it is never enabled by default.
 */
@Component
public class SyntheticQuranDataProvider implements QuranDataProvider {
    public static final String KEY = "synthetic-test";

    @Override public String providerKey() { return KEY; }

    @Override
    public DatasetPayload parse(InputStream inputStream, ImportMetadata metadata) {
        List<SurahData> surahs = List.of(
                new SurahData(1, "سورة اختبار ١", "Test Surah 1", 2, Map.of("synthetic", true)),
                new SurahData(2, "سورة اختبار ٢", "Test Surah 2", 1, Map.of("synthetic", true)));
        List<AyahData> ayahs = List.of(
                new AyahData(1, 1, "SYNTHETIC TEST AYAH 1:1 - NOT QURAN TEXT", 1, 1, 1, 1, 1, Map.of("synthetic", true)),
                new AyahData(1, 2, "SYNTHETIC TEST AYAH 1:2 - NOT QURAN TEXT", 1, 1, 1, 2, 2, Map.of("synthetic", true)),
                new AyahData(2, 1, "SYNTHETIC TEST AYAH 2:1 - NOT QURAN TEXT", 1, 2, 2, 1, 1, Map.of("synthetic", true)));
        List<PageData> pages = List.of(
                new PageData(1, null, null, null, "NORMALIZED_LINES_15"),
                new PageData(2, null, null, null, "NORMALIZED_LINES_15"));
        List<RegionData> regions = new ArrayList<>();
        regions.add(new RegionData(1, 1, 1, 0, 0, 0.0, 1, 1.0 / 15, true, 1));
        regions.add(new RegionData(1, 2, 1, 0, 0, 1.0 / 15, 1, 1.0 / 15, true, 2));
        regions.add(new RegionData(2, 1, 2, 0, 0, 0.0, 1, 1.0 / 15, true, 1));
        return new DatasetPayload("synthetic_test_json", true, surahs, ayahs, pages, regions);
    }
}
