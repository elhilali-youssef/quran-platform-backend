package com.example.quranplatform.quran.dto;

import java.time.Instant;
import java.util.UUID;

public record DatasetDto(UUID id, UUID editionId, String editionCode, String editionName, String editionStatus,
                         String versionLabel, String status, String sourceName, String sourceVersion, String sourceUrl,
                         String licenseName, String licenseUrl, String attribution, String checksumSha256,
                         String sourceFormat, boolean synthetic, int totalAyahs, int surahCount, int pageCount,
                         UUID importedBy, Instant importedAt, UUID publishedBy, Instant publishedAt,
                         ValidationReport validationReport) {}
