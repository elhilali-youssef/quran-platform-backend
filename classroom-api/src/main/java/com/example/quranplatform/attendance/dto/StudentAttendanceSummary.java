package com.example.quranplatform.attendance.dto;

import java.util.UUID;

public record StudentAttendanceSummary(UUID studentId, String studentName, int sessionsCount, int markedCount,
                                       int unmarkedCount, int present, int late, int absent, int excused, int partial,
                                       double attendanceRatePercent) {}
