package com.example.quranplatform.course.dto;

import java.time.Instant;
import java.util.UUID;

public record CourseVersionDto(UUID id, UUID courseId, int versionNumber, String status, Instant publishedAt, UUID publishedBy,
                         UUID createdBy, int contentSchemaVersion, Instant createdAt) {}
