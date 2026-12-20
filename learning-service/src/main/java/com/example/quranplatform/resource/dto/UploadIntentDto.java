package com.example.quranplatform.resource.dto;

import java.time.Instant;
import java.util.UUID;

public record UploadIntentDto(UUID resourceId, String objectKey, String uploadUrl, String method, long maxBytes,
                              String contentType, Instant expiresAt) {}
