package com.example.quranplatform.blackboard.dto;

import java.time.Instant;
import java.util.UUID;

public record BoardSummaryDto(UUID id, UUID sessionId, UUID groupId, String title, UUID ownerId, String visibility,
                              String status, UUID createdBy, int pageCount, Instant createdAt, Instant updatedAt) {}
