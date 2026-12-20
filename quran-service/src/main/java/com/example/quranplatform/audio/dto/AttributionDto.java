package com.example.quranplatform.audio.dto;

import java.time.Instant;
import java.util.UUID;

public record AttributionDto(UUID id, String sourceName, String sourceUrl, String licenseName, String licenseUrl,
                             String attributionText, String notes, UUID verifiedBy, Instant verifiedAt) {}
