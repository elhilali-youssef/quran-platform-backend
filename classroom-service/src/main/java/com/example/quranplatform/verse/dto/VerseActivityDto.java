package com.example.quranplatform.verse.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record VerseActivityDto(UUID id, UUID sessionId, UUID groupId, UUID studentId, UUID editionId, UUID ayahId,
                          int surahNumber, int ayahNumber, String ayahText, String activityType,
                          List<VerseDefinition> definitions, List<VerseSection> sections,
                          String speechText, String reflectionText, String status,
                          Instant submittedAt, String teacherFeedback, UUID reviewedBy, Instant reviewedAt,
                          Integer presentedOrder, Instant presentedAt, UUID presentedBy, int statusVersion,
                          Instant createdAt, Instant updatedAt, List<VerseActivityHistoryDto> history) {}
