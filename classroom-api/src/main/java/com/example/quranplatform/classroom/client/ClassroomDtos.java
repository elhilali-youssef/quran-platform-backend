package com.example.quranplatform.classroom.client;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

public final class ClassroomDtos {
    private ClassroomDtos() {}

    public record SessionInternal(UUID id, UUID groupId, UUID scheduleId, Instant scheduledStartAt, Instant scheduledEndAt,
                                  String timezone, String topic, String objectives, String meetUrl, String meetSpaceResourceName,
                                  String status, Instant publishedAt, Instant cancelledAt, String cancellationReason,
                                  UUID createdBy, boolean verseActivityEnabled, Instant verseActivityDeadline,
                                  Instant attendanceFinalizedAt, UUID attendanceFinalizedBy, Instant createdAt, Instant updatedAt,
                                  boolean summaryPresent) {
        public LocalDate scheduledLocalDate() {
            ZoneId zone = timezone == null || timezone.isBlank() ? ZoneId.of("UTC") : ZoneId.of(timezone);
            return scheduledStartAt.atZone(zone).toLocalDate();
        }
    }

    public record UpcomingQuery(List<UUID> groupIds, int limit) {}
    public record RangeQuery(List<UUID> groupIds, Instant from, Instant to) {}
    public record FollowupInternal(UUID id, UUID groupId, UUID studentId, String triggerType, String status,
                                   int consecutiveAbsences, int rollingAbsences, Instant detectedAt,
                                   UUID handledBy, Instant handledAt) {}
    public record ExportInternal(UUID id, UUID sessionId, UUID groupId, String format, String status, Long sizeBytes,
                                 UUID requestedBy, Instant generatedAt) {}
    public record AttendanceStatusCounts(java.util.Map<String, Integer> counts) {}
    public record SessionStats(long total, long cancelled, long completed) {}
}
