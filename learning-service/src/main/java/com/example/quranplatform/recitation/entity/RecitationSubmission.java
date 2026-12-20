package com.example.quranplatform.recitation.entity;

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
@Table(name = "recitation_submissions", indexes = {
        @Index(name = "idx_recitation_submissions_assignment", columnList = "assignment_id, student_id"),
        @Index(name = "idx_recitation_submissions_student", columnList = "student_id, created_at")
})
@Getter @Setter @NoArgsConstructor
public class RecitationSubmission extends BaseEntity {
    @Column(nullable = false)
    private UUID assignmentId;
    @Column(nullable = false)
    private UUID submissionId;
    @Column(nullable = false)
    private UUID studentId;
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private UUID resourceId;
    @Column(nullable = false)
    private boolean consentConfirmed;
    private Integer durationSeconds;
    @Column(nullable = false)
    private boolean current = true;
    @Column(nullable = false, length = 20)
    private String status = "SUBMITTED";
    private Instant reviewedAt;
    private UUID reviewedBy;
    @Column(columnDefinition = "text")
    private String feedback;
}
