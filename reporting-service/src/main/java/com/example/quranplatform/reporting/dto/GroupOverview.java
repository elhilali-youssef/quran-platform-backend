package com.example.quranplatform.reporting.dto;

import java.util.UUID;

public record GroupOverview(UUID groupId, String groupName, String status, int activeStudents, int upcomingSessionsNext7Days,
                            int pendingCorrections, int pendingAssignmentReviews, int openAbsenceFollowups) {}
