package com.example.quranplatform.reporting.dto;

import com.example.quranplatform.attendance.dto.GroupAttendanceDto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

public record GroupReportDto(UUID groupId, String groupName, LocalDate from, LocalDate to, GroupSessionStats sessionStats,
                             GroupAttendanceDto attendance, Map<String, Integer> correctionsByStatus,
                             int pendingAssignmentReviews, int activeAssignments, Map<String, Integer> followupsByStatus,
                             int attendanceExportCount, Instant generatedAt) {}
