package com.example.quranplatform.reporting.dto;

public record GroupSessionStats(int total, int cancelled, int completed, int live, int published, int planned,
                                int upcoming, int attendanceFinalized) {}
