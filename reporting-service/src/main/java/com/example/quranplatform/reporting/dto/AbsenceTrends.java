package com.example.quranplatform.reporting.dto;

import java.util.Map;

public record AbsenceTrends(int windowDays, Map<String, Integer> attendanceStatusCounts, int followupsCreatedInWindow,
                            Map<String, Integer> followupsByStatus) {}
