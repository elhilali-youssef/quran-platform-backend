package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record CorrectionSummary(UUID id, UUID sessionId, UUID groupId, int surahNumber, int ayahNumber,
                                String status, String observation, Instant publishedAt, Instant createdAt) {}
