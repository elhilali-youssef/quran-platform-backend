package com.example.quranplatform.reporting.controller;

import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.reporting.dto.AdminReportDto;
import com.example.quranplatform.reporting.dto.GroupReportDto;
import com.example.quranplatform.reporting.dto.ResponsibleReportDto;
import com.example.quranplatform.reporting.dto.StudentReportDto;
import com.example.quranplatform.reporting.dto.TeacherReportDto;
import com.example.quranplatform.reporting.service.ReportingService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@Tag(name = "Reports & dashboards")
public class ReportingController {
    private final ReportingService service;
    private final CurrentUserService currentUserService;

    @GetMapping("/me")
    public StudentReportDto studentReport() {
        return service.studentReport(currentUserService.requireCurrentUser());
    }

    @GetMapping("/teacher")
    public TeacherReportDto teacherReport(@RequestParam(required = false) UUID groupId) {
        return service.teacherReport(currentUserService.requireCurrentUser(), groupId);
    }

    @GetMapping("/responsible")
    public ResponsibleReportDto responsibleReport(@RequestParam(required = false) UUID groupId) {
        return service.responsibleReport(currentUserService.requireCurrentUser(), groupId);
    }

    @GetMapping("/admin")
    public AdminReportDto adminReport() {
        return service.adminReport(currentUserService.requireCurrentUser());
    }

    @GetMapping("/groups/{groupId}")
    public GroupReportDto groupReport(@PathVariable UUID groupId,
                                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.groupReport(currentUserService.requireCurrentUser(), groupId, from, to);
    }
}
