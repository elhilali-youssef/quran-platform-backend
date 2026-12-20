package com.example.quranplatform.reporting.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.reporting.dto.AdminReportDto;
import com.example.quranplatform.reporting.dto.GroupReportDto;
import com.example.quranplatform.reporting.dto.ResponsibleReportDto;
import com.example.quranplatform.reporting.dto.StudentReportDto;
import com.example.quranplatform.reporting.dto.TeacherReportDto;

import java.time.LocalDate;
import java.util.UUID;

public interface ReportingService {
    StudentReportDto studentReport(CurrentUser actor);
    TeacherReportDto teacherReport(CurrentUser actor, UUID filterGroupId);
    ResponsibleReportDto responsibleReport(CurrentUser actor, UUID filterGroupId);
    GroupReportDto groupReport(CurrentUser actor, UUID groupId, LocalDate from, LocalDate to);
    AdminReportDto adminReport(CurrentUser actor);
}
