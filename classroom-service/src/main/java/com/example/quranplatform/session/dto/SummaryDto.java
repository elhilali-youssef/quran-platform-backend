package com.example.quranplatform.session.dto;

import java.time.Instant;
import java.util.UUID;

public record SummaryDto(UUID id, UUID sessionId, String summaryText, String lessonNotes, String status,
                         Instant publishedAt, UUID publishedBy, UUID createdBy, Instant updatedAt) {}
