package com.example.quranplatform.reporting.dto;

import java.util.List;

public record AttendanceCompletion(int recentSessionsCount, int finalizedRecentCount, int pendingFinalizationCount,
                                   List<PendingAttendanceItem> pendingFinalization) {}
