package com.example.quranplatform.assignment.dto;

import java.time.Instant;
import java.util.UUID;

public record AssignmentDto(UUID id, UUID groupId, UUID sessionId, UUID courseLessonId, UUID tajweedRuleId, UUID editionId,
                            Integer surahNumber, Integer ayahNumber, Integer rangeEndSurahNumber, Integer rangeEndAyahNumber,
                            String title, String instructions, String submissionType, Instant dueAt,
                            boolean allowLateSubmissions, String status, UUID createdBy, int maxAttempts,
                            Instant createdAt, Instant updatedAt) {}
