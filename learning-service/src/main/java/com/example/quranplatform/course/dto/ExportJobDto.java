package com.example.quranplatform.course.dto;

import java.time.Instant;
import java.util.UUID;

public record ExportJobDto(UUID id, UUID courseId, UUID courseVersionId, String format, String status, int progress,
                           String errorCode, String errorMessage, UUID requestedBy, Instant createdAt, Instant startedAt,
                           Instant completedAt, String downloadUrl) {}
