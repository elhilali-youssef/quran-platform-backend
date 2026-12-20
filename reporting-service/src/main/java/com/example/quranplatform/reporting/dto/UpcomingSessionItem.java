package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record UpcomingSessionItem(UUID id, UUID groupId, String groupName, String topic, Instant scheduledStartAt,
                                  Instant scheduledEndAt, String timezone, String status, boolean hasSummary,
                                  boolean attendanceFinalized) {}
