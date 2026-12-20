package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record ResponsibleGroupOverview(UUID groupId, String groupName, int activeStudents, int upcomingSessionsNext7Days,
                                       Instant nextSessionAt, int unfinalizedPastSessionsLast14Days,
                                       int openAbsenceFollowups) {}
