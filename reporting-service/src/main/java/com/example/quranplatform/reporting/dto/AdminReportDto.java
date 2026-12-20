package com.example.quranplatform.reporting.dto;

import java.util.Map;
import java.util.UUID;

public record AdminReportDto(UUID userId, long usersTotal, long usersActive, long usersInactive,
                             long groupsTotal, long groupsActive, long groupsArchived,
                             long sessionsTotal, long sessionsCancelled, long sessionsCompleted,
                             long resourcesAvailable, long coursesTotal,
                             Map<String, Long> outboxByStatus, Map<String, Long> deliveryAttemptsByStatus,
                             long notificationsTotal, boolean jobsEnabled, String storageType,
                             AdminIntegrationsDto integrations, AdminQuranDto quran) {}
