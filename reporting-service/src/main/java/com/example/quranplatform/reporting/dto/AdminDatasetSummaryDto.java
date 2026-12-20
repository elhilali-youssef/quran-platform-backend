package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record AdminDatasetSummaryDto(UUID id, UUID editionId, String versionLabel, String status,
                                     boolean synthetic, int totalAyahs, Instant importedAt, Instant publishedAt) {}
