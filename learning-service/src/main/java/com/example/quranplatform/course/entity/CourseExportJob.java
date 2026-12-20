package com.example.quranplatform.course.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "course_export_jobs", indexes = {
        @Index(name = "idx_course_export_jobs_status", columnList = "status, created_at"),
        @Index(name = "idx_course_export_jobs_course", columnList = "course_id")
})
@Getter @Setter @NoArgsConstructor
public class CourseExportJob extends BaseEntity {
    @Column(nullable = false)
    private UUID courseId;
    @Column(nullable = false)
    private UUID courseVersionId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExportFormat format;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExportJobStatus status = ExportJobStatus.PENDING;
    @Column(nullable = false)
    private int progress;
    @Column(length = 500)
    private String outputObjectKey;
    @Column(length = 200)
    private String outputContentType;
    @Column(length = 120)
    private String errorCode;
    @Column(length = 2000)
    private String errorMessage;
    @Column(nullable = false)
    private UUID requestedBy;
    private Instant startedAt;
    private Instant completedAt;
    @Column(length = 128)
    private String idempotencyKey;
}
