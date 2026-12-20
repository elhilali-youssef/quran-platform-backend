package com.example.quranplatform.verse.dto;

import java.time.Instant;
import java.util.UUID;

public record VerseActivityHistoryDto(UUID id, String fromStatus, String toStatus, UUID changedBy, String note, Instant createdAt) {}
