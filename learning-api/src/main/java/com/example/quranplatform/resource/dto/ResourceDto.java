package com.example.quranplatform.resource.dto;

import java.time.Instant;
import java.util.UUID;

public record ResourceDto(UUID id, UUID ownerId, UUID groupId, String purpose, String title, String description,
                          String originalFilename, String contentType, long sizeBytes, String checksumSha256,
                          String status, String scanStatus, String scanDetail, UUID createdBy,
                          Instant uploadExpiresAt, Instant uploadedAt, Instant scannedAt, Instant createdAt) {}
