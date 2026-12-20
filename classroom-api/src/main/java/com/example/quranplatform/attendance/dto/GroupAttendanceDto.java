package com.example.quranplatform.attendance.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record GroupAttendanceDto(UUID groupId, LocalDate from, LocalDate to, int sessionsCount,
                                 int cancelledSessionsCount, int recordedSessionsCount,
                                 List<StudentAttendanceSummary> students, List<AbsenceFollowupDto> followups) {}
