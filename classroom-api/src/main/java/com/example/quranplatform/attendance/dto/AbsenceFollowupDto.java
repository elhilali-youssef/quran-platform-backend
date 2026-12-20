package com.example.quranplatform.attendance.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AbsenceFollowupDto(UUID id, UUID studentId, UUID groupId, String triggerType, String status,
                                 int thresholdUsed, int windowDays, int consecutiveAbsences, int rollingAbsences,
                                 List<Map<String, Object>> evidence, String dedupeKey, Instant detectedAt,
                                 UUID createdBy, UUID handledBy, Instant handledAt, String resolutionNote,
                                 Instant createdAt, Instant updatedAt) {}
