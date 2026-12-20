package com.example.quranplatform.recitation.entity;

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
@Table(name = "recitation_corrections", indexes = {
        @Index(name = "idx_corrections_student_status", columnList = "student_id, status, created_at"),
        @Index(name = "idx_corrections_session", columnList = "session_id"),
        @Index(name = "idx_corrections_group", columnList = "group_id")
})
@Getter @Setter @NoArgsConstructor
public class RecitationCorrection extends BaseEntity {
    @Column(nullable = false)
    private UUID studentId;
    @Column(nullable = false)
    private UUID sessionId;
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private UUID editionId;
    @Column(nullable = false)
    private UUID ayahId;
    @Column(nullable = false)
    private int surahNumber;
    @Column(nullable = false)
    private int ayahNumber;
    private Integer rangeEndSurahNumber;
    private Integer rangeEndAyahNumber;
    private UUID tajweedRuleId;
    @Column(nullable = false, columnDefinition = "text")
    private String observation;
    @Column(columnDefinition = "text")
    private String explanation;
    @Column(columnDefinition = "text")
    private String practiceRecommendation;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CorrectionStatus status = CorrectionStatus.DRAFT;
    private Instant publishedAt;
    private UUID publishedBy;
    private UUID resolvedBy;
    private Instant resolvedAt;
    @Column(nullable = false)
    private UUID createdBy;
    private UUID lastModifiedBy;
    private Instant lastPracticeAt;
    private UUID lastPracticeBy;
    @Column(nullable = false)
    private int statusVersion = 0;
}
