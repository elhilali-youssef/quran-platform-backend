package com.example.quranplatform.attendance.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "attendance_exports", indexes = {
        @Index(name = "idx_attendance_exports_session", columnList = "session_id"),
        @Index(name = "idx_attendance_exports_group", columnList = "group_id")
})
@Getter @Setter @NoArgsConstructor
public class AttendanceExport extends BaseEntity {
    @Column(nullable = false)
    private UUID sessionId;
    @Column(nullable = false)
    private UUID groupId;
    @Column(length = 40)
    private String format = "PNG";
    @Column(length = 20)
    private String status = "COMPLETED";
    @Column(length = 500)
    private String objectKey;
    @Column(length = 100)
    private String contentType;
    private Long sizeBytes;
    @Column(length = 120)
    private String checksumSha256;
    @Column(nullable = false)
    private UUID requestedBy;
    @Column(nullable = false)
    private Instant generatedAt = Instant.now();
    @Column(length = 2000)
    private String errorMessage;
}
