package com.example.quranplatform.assignment.dto;

import com.example.quranplatform.assignment.entity.AssignmentSubmissionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record CreateAssignmentRequest(@NotBlank @Size(max = 250) String title, @NotBlank @Size(max = 10000) String instructions,
                                      @NotNull AssignmentSubmissionType submissionType, UUID courseLessonId, UUID tajweedRuleId,
                                      UUID editionId, Integer surahNumber, Integer ayahNumber, Integer rangeEndSurahNumber,
                                      Integer rangeEndAyahNumber, Instant dueAt, Boolean allowLateSubmissions,
                                      @Min(1) @Max(50) Integer maxAttempts) {}
