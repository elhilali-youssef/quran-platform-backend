package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record PendingAttendanceItem(UUID sessionId, UUID groupId, String groupName, String topic,
                                    Instant scheduledStartAt, Instant scheduledEndAt) {}
