package com.example.quranplatform.assignment.entity;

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

import java.util.UUID;

@Entity
@Table(name = "assignment_submission_reviews", indexes = {
        @Index(name = "idx_submission_reviews_submission", columnList = "submission_id, created_at")
})
@Getter @Setter @NoArgsConstructor
public class AssignmentSubmissionReview extends BaseEntity {
    @Column(nullable = false)
    private UUID submissionId;
    @Column(nullable = false)
    private UUID reviewerId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AssignmentSubmissionStatus decision;
    @Column(columnDefinition = "text")
    private String feedback;
    private Integer score;
}
