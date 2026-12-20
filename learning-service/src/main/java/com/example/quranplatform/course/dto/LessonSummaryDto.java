package com.example.quranplatform.course.dto;

import java.util.UUID;

public record LessonSummaryDto(UUID id, UUID moduleId, String title, Integer durationMinutes, int orderIndex,
                               String status, long contentVersion) {}
