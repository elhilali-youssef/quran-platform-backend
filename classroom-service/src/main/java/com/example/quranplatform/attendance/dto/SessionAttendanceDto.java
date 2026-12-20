package com.example.quranplatform.attendance.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record SessionAttendanceDto(UUID sessionId, UUID groupId, boolean finalized, Instant finalizedAt, UUID finalizedBy,
                                   int totalStudents, int markedCount, int unmarkedCount, Map<String, Integer> counts,
                                   List<AttendanceRecordDto> records) {}
