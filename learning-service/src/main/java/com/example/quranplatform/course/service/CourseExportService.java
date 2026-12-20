package com.example.quranplatform.course.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.CreateExportRequest;
import com.example.quranplatform.course.dto.ExportDownloadDto;
import com.example.quranplatform.course.dto.ExportJobDto;

import java.util.List;
import java.util.UUID;

public interface CourseExportService {
    ExportJobDto createExport(CurrentUser actor, UUID courseId, CreateExportRequest req);
    ExportJobDto getJob(CurrentUser actor, UUID jobId);
    ExportDownloadDto download(CurrentUser actor, UUID jobId);
    List<ExportJobDto> listJobs(CurrentUser actor, UUID courseId);
    void processJob(UUID jobId);
}
