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

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "assignments", indexes = {
        @Index(name = "idx_assignments_group", columnList = "group_id, status"),
        @Index(name = "idx_assignments_session", columnList = "session_id"),
        @Index(name = "idx_assignments_due", columnList = "due_at")
})
@Getter @Setter @NoArgsConstructor
public class Assignment extends BaseEntity {
    @Column(nullable = false)
    private UUID groupId;
    private UUID sessionId;
    private UUID courseLessonId;
    private UUID tajweedRuleId;
    private UUID editionId;
    private Integer surahNumber;
    private Integer ayahNumber;
    private Integer rangeEndSurahNumber;
    private Integer rangeEndAyahNumber;
    @Column(nullable = false, length = 250)
    private String title;
    @Column(nullable = false, columnDefinition = "text")
    private String instructions;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AssignmentSubmissionType submissionType;
    private Instant dueAt;
    @Column(nullable = false)
    private boolean allowLateSubmissions = true;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AssignmentStatus status = AssignmentStatus.PUBLISHED;
    @Column(nullable = false)
    private UUID createdBy;
    @Column(nullable = false)
    private int maxAttempts = 5;
}
