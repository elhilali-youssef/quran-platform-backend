package com.example.quranplatform.attendance.dto;

import java.time.Instant;
import java.util.UUID;

public record AttendanceExportDto(UUID id, UUID sessionId, UUID groupId, String format, String status,
                                  String contentType, Long sizeBytes, String checksumSha256, UUID requestedBy,
                                  Instant generatedAt, String downloadUrl, Long expiresInSeconds) {}
