package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record PendingCorrectionItem(UUID id, UUID groupId, UUID studentId, UUID sessionId, int surahNumber, int ayahNumber,
                                    String status, Instant createdAt, Instant publishedAt) {}
