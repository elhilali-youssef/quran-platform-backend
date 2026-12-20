package com.example.quranplatform.assignment.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "assignment_submissions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_assignment_student_attempt", columnNames = {"assignment_id", "student_id", "attempt_number"})
}, indexes = {
        @Index(name = "idx_submissions_assignment_student", columnList = "assignment_id, student_id"),
        @Index(name = "idx_submissions_student", columnList = "student_id, created_at"),
        @Index(name = "idx_submissions_status", columnList = "status")
})
@Getter @Setter @NoArgsConstructor
public class AssignmentSubmission extends BaseEntity {
    @Column(nullable = false)
    private UUID assignmentId;
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private UUID studentId;
    @Column(nullable = false)
    private int attemptNumber;
    @Column(nullable = false)
    private boolean current = true;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AssignmentSubmissionStatus status = AssignmentSubmissionStatus.SUBMITTED;
    @Column(columnDefinition = "text")
    private String textContent;
    private UUID resourceId;
    private UUID audioResourceId;
    @Column(columnDefinition = "text")
    private String acknowledgementNote;
    @Column(nullable = false)
    private boolean late;
    @Column(nullable = false)
    private Instant submittedAt = Instant.now();
    private Instant lastReviewedAt;
    private UUID lastReviewedBy;
    private Integer score;
    @Column(length = 2000)
    private String lastFeedback;
    private UUID recitationSubmissionId;
}
