package com.example.quranplatform.admin.dto;

import java.time.Instant;
import java.util.UUID;

public record AuditEventDto(UUID id, UUID actorId, String actorSubject, String action, String targetType,
                            String targetId, String beforeJson, String afterJson, String reason,
                            String correlationId, String ipAddress, Instant createdAt) {}
