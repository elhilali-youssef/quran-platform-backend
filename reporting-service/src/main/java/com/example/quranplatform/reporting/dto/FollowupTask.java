package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record FollowupTask(UUID id, UUID groupId, String groupName, UUID studentId, String triggerType, String status,
                           int consecutiveAbsences, int rollingAbsences, Instant detectedAt, UUID handledBy,
                           Instant handledAt) {}
