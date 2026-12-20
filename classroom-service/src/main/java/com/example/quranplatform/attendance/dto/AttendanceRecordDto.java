package com.example.quranplatform.attendance.dto;

import java.time.Instant;
import java.util.UUID;

public record AttendanceRecordDto(UUID attendanceId, UUID studentId, String studentName, String status, String note,
                                  UUID recordedBy, Instant recordedAt, UUID updatedBy, Instant updatedAt) {}
