package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record ExportHistoryItem(UUID id, UUID sessionId, UUID groupId, String format, String status, Long sizeBytes,
                                UUID requestedBy, Instant generatedAt) {}
