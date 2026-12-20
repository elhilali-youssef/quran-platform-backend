package com.example.quranplatform.quran.provider;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

public interface QuranDataProvider {
    String providerKey();

    DatasetPayload parse(InputStream inputStream, ImportMetadata metadata) throws IOException;

    record ImportMetadata(String editionCode, String editionName, String riwayahCode, String versionLabel,
                          String sourceName, String sourceVersion, String sourceUrl, String licenseName,
                          String licenseUrl, String attribution, String declaredTotalAyahs) {}

    record SurahData(int number, String nameAr, String nameEn, int ayahCount, Map<String, Object> metadata) {}
    record AyahData(int surahNumber, int ayahNumber, String text, Integer juz, Integer pageStart, Integer pageEnd,
                    Integer lineStart, Integer lineEnd, Map<String, Object> metadata) {}
    record PageData(int pageNumber, String imageObjectKey, Integer width, Integer height, String coordinateSpace) {}
    record RegionData(int surahNumber, int ayahNumber, int pageNumber, int regionIndex, double x, double y,
                      double width, double height, boolean normalized, Integer lineIndex) {}
    record DatasetPayload(String sourceFormat, boolean synthetic, List<SurahData> surahs, List<AyahData> ayahs,
                          List<PageData> pages, List<RegionData> regions) {}
}
