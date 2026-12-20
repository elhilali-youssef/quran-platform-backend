package com.example.quranplatform.course.service;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.course.entity.CourseExportJob;
import com.example.quranplatform.course.entity.ExportJobStatus;
import com.example.quranplatform.course.repository.CourseExportJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CourseExportWorker {
    private final CourseExportJobRepository jobRepository;
    private final CourseExportService exportService;
    private final AppProperties properties;

    @Scheduled(fixedDelayString = "${app.jobs.export-interval-ms:3000}")
    public void poll() {
        if (!properties.getJobs().isEnabled()) return;
        processPending();
    }

    /** Processes pending export jobs; each job runs in its own transactional service call. */
    public int processPending() {
        List<CourseExportJob> jobs = jobRepository.findPending(ExportJobStatus.PENDING, PageRequest.of(0, 5));
        for (CourseExportJob job : jobs) exportService.processJob(job.getId());
        return jobs.size();
    }
}
