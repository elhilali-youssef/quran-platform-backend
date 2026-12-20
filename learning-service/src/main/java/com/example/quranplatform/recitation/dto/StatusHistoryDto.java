package com.example.quranplatform.recitation.dto;

import java.time.Instant;
import java.util.UUID;

public record StatusHistoryDto(UUID id, String fromStatus, String toStatus, UUID changedBy, String note, Instant createdAt) {}
