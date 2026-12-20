package com.example.quranplatform.recitation.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CorrectionDto(UUID id, UUID studentId, UUID sessionId, UUID groupId, UUID editionId, UUID ayahId,
                            int surahNumber, int ayahNumber, Integer rangeEndSurahNumber, Integer rangeEndAyahNumber,
                            UUID tajweedRuleId, String tajweedRuleNameAr, String observation, String explanation,
                            String practiceRecommendation, String status, Instant publishedAt, UUID publishedBy,
                            UUID resolvedBy, Instant resolvedAt, UUID createdBy, UUID lastModifiedBy,
                            Instant lastPracticeAt, UUID lastPracticeBy, int statusVersion,
                            Instant createdAt, Instant updatedAt, List<StatusHistoryDto> history) {}
