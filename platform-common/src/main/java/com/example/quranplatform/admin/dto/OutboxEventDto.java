package com.example.quranplatform.admin.dto;

import java.time.Instant;
import java.util.UUID;

public record OutboxEventDto(UUID id, String aggregateType, String aggregateId, String eventType, String payloadJson,
                             String status, int attempts, String idempotencyKey, Instant availableAt,
                             Instant processedAt, String lastError, Instant createdAt, Instant updatedAt) {}
