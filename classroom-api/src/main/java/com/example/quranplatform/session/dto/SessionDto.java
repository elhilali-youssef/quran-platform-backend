package com.example.quranplatform.session.dto;

import java.time.Instant;
import java.util.UUID;

public record SessionDto(UUID id, UUID groupId, UUID scheduleId, Instant scheduledStartAt, Instant scheduledEndAt,
                         String timezone, String topic, String objectives, String meetUrl, String meetSpaceResourceName,
                         String status, Instant publishedAt, Instant cancelledAt, String cancellationReason,
                         UUID createdBy, boolean verseActivityEnabled, Instant verseActivityDeadline,
                         Instant attendanceFinalizedAt, UUID attendanceFinalizedBy, Instant createdAt, Instant updatedAt) {}
