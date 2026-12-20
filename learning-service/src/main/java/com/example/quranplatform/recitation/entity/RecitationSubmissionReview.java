package com.example.quranplatform.recitation.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "recitation_submission_reviews", indexes = {
        @Index(name = "idx_recitation_reviews_submission", columnList = "recitation_submission_id, created_at")
})
@Getter @Setter @NoArgsConstructor
public class RecitationSubmissionReview extends BaseEntity {
    @Column(nullable = false)
    private UUID recitationSubmissionId;
    @Column(nullable = false)
    private UUID reviewerId;
    @Column(nullable = false, length = 30)
    private String status;
    @Column(columnDefinition = "text")
    private String feedback;
}
