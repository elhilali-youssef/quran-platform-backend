package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ResponsibleReportDto(UUID userId, List<ResponsibleGroupOverview> groups,
                                   List<UpcomingSessionItem> upcomingSessions, AttendanceCompletion attendanceCompletion,
                                   AbsenceTrends absenceTrends, List<FollowupTask> followupTasks,
                                   List<ExportHistoryItem> exportHistory, Instant generatedAt) {}
