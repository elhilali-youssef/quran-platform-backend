package com.example.quranplatform.course.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CourseAssignmentDto(UUID id, UUID courseId, UUID courseVersionId, UUID groupId, Instant assignedAt, UUID assignedBy,
                            LocalDate availableFrom, LocalDate availableUntil) {}
