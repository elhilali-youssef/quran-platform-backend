package com.example.quranplatform.audio.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateAssetRequest(@NotNull UUID reciterId, UUID editionId, @NotNull UUID riwayahId,
                                 @Min(1) int surahNumber, @Min(1) int ayahStart, @Min(1) int ayahEnd,
                                 @Size(max = 300) String title, @Size(max = 1000) String externalUrl,
                                 @Size(max = 500) String objectKey, @NotBlank @Size(max = 20) String format,
                                 Long durationMs, @Size(max = 64) String checksumSha256,
                                 @NotBlank @Size(max = 200) String licenseName, @Size(max = 1000) String licenseUrl,
                                 @NotBlank @Size(max = 2000) String attribution, UUID attributionId,
                                 @NotNull List<SegmentRequest> segments) {}
