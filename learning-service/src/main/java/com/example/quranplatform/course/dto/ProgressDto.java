package com.example.quranplatform.course.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record ProgressDto(UUID id, UUID lessonId, UUID courseId, String status, int progressPercent,
                          Map<String, Object> lastLocation, Instant startedAt, Instant completedAt, Instant updatedAt) {}
