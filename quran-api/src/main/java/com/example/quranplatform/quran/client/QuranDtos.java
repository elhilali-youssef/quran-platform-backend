package com.example.quranplatform.quran.client;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class QuranDtos {
    private QuranDtos() {}
    public record DatasetSummary(UUID id, UUID editionId, String versionLabel, String status, boolean synthetic,
                                 int totalAyahs, Instant importedAt, Instant publishedAt) {}
    public record EditionStats(long editionsTotal, long editionsPublished, List<DatasetSummary> recentDatasets) {}
    public record ReadingPositionSummary(UUID editionId, int surahNumber, int ayahNumber, Integer pageNumber, Instant updatedAt) {}
}
