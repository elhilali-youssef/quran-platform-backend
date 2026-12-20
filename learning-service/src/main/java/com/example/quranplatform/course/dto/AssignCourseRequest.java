package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.NotEmpty;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AssignCourseRequest(UUID versionId, @NotEmpty List<UUID> groupIds, LocalDate availableFrom, LocalDate availableUntil) {}
