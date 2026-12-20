package com.example.quranplatform.session.dto;

import java.time.Instant;
import java.util.UUID;

public record SessionHistoryDto(UUID id, UUID changedBy, String changeType, String beforeJson, String afterJson,
                         String reason, Instant createdAt) {}
