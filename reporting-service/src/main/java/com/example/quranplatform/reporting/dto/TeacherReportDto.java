package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TeacherReportDto(UUID userId, List<GroupOverview> groups, List<UpcomingSessionItem> upcomingSessions,
                               int pendingCorrectionsCount, int studentsWithPendingCorrections,
                               List<PendingCorrectionItem> pendingCorrections, int pendingAssignmentReviews,
                               List<ReviewQueueItem> assignmentReviewQueue, List<ActivityItem> recentActivity,
                               Instant generatedAt) {}
