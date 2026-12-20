package com.example.quranplatform.audio.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AssetDto(UUID id, UUID reciterId, UUID editionId, UUID riwayahId, int surahNumber, int ayahStart,
                       int ayahEnd, String title, String format, String externalUrl, String objectKey,
                       Long durationMs, String checksumSha256, String licenseName, String licenseUrl,
                       String attribution, String verificationStatus, String verificationNotes, UUID verifiedBy,
                       Instant verifiedAt, List<SegmentDto> segments) {}
