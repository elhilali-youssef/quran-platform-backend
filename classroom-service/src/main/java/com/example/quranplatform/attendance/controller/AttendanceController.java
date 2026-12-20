package com.example.quranplatform.attendance.controller;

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
import com.example.quranplatform.attendance.service.AttendanceService;
import com.example.quranplatform.common.security.CurrentUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Attendance & absence follow-up")
public class AttendanceController {
    private final AttendanceService service;
    private final CurrentUserService currentUserService;

    @GetMapping("/sessions/{sessionId}/attendance")
    public SessionAttendanceDto get(@PathVariable UUID sessionId) {
        return service.getSessionAttendance(currentUserService.requireCurrentUser(), sessionId);
    }

    @PutMapping("/sessions/{sessionId}/attendance")
    public SessionAttendanceDto markBulk(@PathVariable UUID sessionId,
                                                           @Valid @RequestBody BulkAttendanceMarkRequest request) {
        return service.markBulk(currentUserService.requireCurrentUser(), sessionId, request);
    }

    @PostMapping("/sessions/{sessionId}/attendance/finalize")
    public SessionAttendanceDto finalizeAttendance(@PathVariable UUID sessionId) {
        return service.finalizeAttendance(currentUserService.requireCurrentUser(), sessionId);
    }

    @PatchMapping("/attendance/{attendanceId}")
    public AttendanceRecordDto patch(@PathVariable UUID attendanceId,
                                                       @Valid @RequestBody PatchAttendanceRequest request) {
        return service.patchRecord(currentUserService.requireCurrentUser(), attendanceId, request);
    }

    @GetMapping("/groups/{groupId}/attendance")
    public GroupAttendanceDto groupAttendance(@PathVariable UUID groupId,
                                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.groupAttendance(currentUserService.requireCurrentUser(), groupId, from, to);
    }

    @PostMapping("/sessions/{sessionId}/attendance/exports")
    @ResponseStatus(HttpStatus.CREATED)
    public AttendanceExportDto createExport(@PathVariable UUID sessionId) {
        return service.createExport(currentUserService.requireCurrentUser(), sessionId);
    }

    @GetMapping("/attendance/exports/{exportId}")
    public AttendanceExportDto getExport(@PathVariable UUID exportId) {
        return service.getExport(currentUserService.requireCurrentUser(), exportId);
    }

    @GetMapping("/attendance/exports/{exportId}/download")
    public AttendanceExportDownloadDto downloadExport(@PathVariable UUID exportId) {
        return service.downloadExport(currentUserService.requireCurrentUser(), exportId);
    }

    @GetMapping("/groups/{groupId}/absence-followups")
    public List<AbsenceFollowupDto> followups(@PathVariable UUID groupId,
                                                                @RequestParam(required = false) AbsenceFollowupStatus status) {
        return service.listFollowups(currentUserService.requireCurrentUser(), groupId, status);
    }

    @PostMapping("/groups/{groupId}/absence-followups/scan")
    public AbsenceScanResultDto scan(@PathVariable UUID groupId) {
        return service.scanGroup(currentUserService.requireCurrentUser(), groupId);
    }

    @PatchMapping("/absence-followups/{followupId}")
    public AbsenceFollowupDto patchFollowup(@PathVariable UUID followupId,
                                                              @Valid @RequestBody PatchAbsenceFollowupRequest request) {
        return service.patchFollowup(currentUserService.requireCurrentUser(), followupId, request);
    }
}
