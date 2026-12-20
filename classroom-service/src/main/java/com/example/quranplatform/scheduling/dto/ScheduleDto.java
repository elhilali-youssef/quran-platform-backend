package com.example.quranplatform.scheduling.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ScheduleDto(UUID id, UUID groupId, String dayOfWeek, String startTime, String endTime, String timezone,
                          String meetUrl, LocalDate effectiveFrom, LocalDate effectiveUntil, boolean active,
                          String defaultTopic, UUID createdBy, Instant createdAt) {}
