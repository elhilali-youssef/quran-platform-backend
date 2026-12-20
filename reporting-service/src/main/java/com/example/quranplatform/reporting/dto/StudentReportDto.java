package com.example.quranplatform.reporting.dto;

import com.example.quranplatform.session.dto.SessionDto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StudentReportDto(UUID userId, String fullName, List<SessionDto> upcomingSessions,
                               int openCorrectionsCount, int practicedCorrectionsCount, int resolvedCorrectionsCount,
                               List<CorrectionSummary> recentCorrections, AssignmentStats assignmentStats,
                               List<PendingAssignment> pendingAssignments, ReadingPositionSummary lastReadingPosition,
                               Instant generatedAt) {}
