package com.example.quranplatform.blackboard.dto;

import java.util.UUID;

public record ExportResultDto(UUID pageId, UUID versionId, int versionNumber, String objectKey, String contentType,
                              String url, long expiresInSeconds) {}
