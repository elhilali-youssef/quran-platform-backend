package com.example.quranplatform.attendance.service;

import com.example.quranplatform.attendance.dto.AbsenceFollowupDto;
import com.example.quranplatform.attendance.dto.AbsenceScanResultDto;
import com.example.quranplatform.attendance.dto.AttendanceExportDownloadDto;
import com.example.quranplatform.attendance.dto.AttendanceExportDto;
import com.example.quranplatform.attendance.dto.AttendanceRecordDto;
import com.example.quranplatform.attendance.dto.BulkAttendanceMarkRequest;
import com.example.quranplatform.attendance.dto.GroupAttendanceDto;
import com.example.quranplatform.attendance.dto.PatchAbsenceFollowupRequest;
import com.example.quranplatform.attendance.dto.PatchAttendanceRequest;
import com.example.quranplatform.attendance.dto.SessionAttendanceDto;
import com.example.quranplatform.attendance.entity.AbsenceFollowupStatus;
import com.example.quranplatform.common.security.CurrentUser;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface AttendanceService {
    SessionAttendanceDto markBulk(CurrentUser actor, UUID sessionId, BulkAttendanceMarkRequest req);
    SessionAttendanceDto getSessionAttendance(CurrentUser actor, UUID sessionId);
    SessionAttendanceDto finalizeAttendance(CurrentUser actor, UUID sessionId);
    AttendanceRecordDto patchRecord(CurrentUser actor, UUID attendanceId, PatchAttendanceRequest req);
    GroupAttendanceDto groupAttendance(CurrentUser actor, UUID groupId, LocalDate from, LocalDate to);
    AttendanceExportDto createExport(CurrentUser actor, UUID sessionId);
    AttendanceExportDto getExport(CurrentUser actor, UUID exportId);
    AttendanceExportDownloadDto downloadExport(CurrentUser actor, UUID exportId);
    AbsenceScanResultDto scanGroup(CurrentUser actor, UUID groupId);
    List<AbsenceFollowupDto> listFollowups(CurrentUser actor, UUID groupId, AbsenceFollowupStatus status);
    AbsenceFollowupDto patchFollowup(CurrentUser actor, UUID followupId, PatchAbsenceFollowupRequest req);
}
