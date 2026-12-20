package com.example.quranplatform.quran.dto;

import java.time.Instant;
import java.util.UUID;

public record EditionDto(UUID id, String code, String name, String riwayahCode, String riwayahNameAr, String riwayahNameEn,
                         String status, String versionLabel, String sourceName, String sourceVersion, String sourceUrl,
                         String licenseName, String licenseUrl, String attribution, String checksumSha256,
                         String sourceFormat, Instant importedAt, Instant publishedAt, int totalAyahs, int surahCount,
                         int pageCount, boolean synthetic) {}
