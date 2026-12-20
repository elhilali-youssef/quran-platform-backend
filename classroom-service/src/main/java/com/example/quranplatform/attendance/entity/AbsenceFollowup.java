package com.example.quranplatform.attendance.entity;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "absence_followups", uniqueConstraints = {
        @UniqueConstraint(name = "uq_absence_followup_dedupe", columnNames = {"dedupe_key"})
}, indexes = {
        @Index(name = "idx_absence_followups_student", columnList = "student_id, status, created_at"),
        @Index(name = "idx_absence_followups_group", columnList = "group_id, status")
})
@Getter @Setter @NoArgsConstructor
public class AbsenceFollowup extends BaseEntity {
    @Column(nullable = false)
    private UUID studentId;
    @Column(nullable = false)
    private UUID groupId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AbsenceTriggerType triggerType;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AbsenceFollowupStatus status = AbsenceFollowupStatus.OPEN;
    @Column(nullable = false)
    private int thresholdUsed;
    @Column(nullable = false)
    private int windowDays;
    @Column(nullable = false)
    private int consecutiveAbsences;
    @Column(nullable = false)
    private int rollingAbsences;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String evidenceJson = "[]";
    @Column(nullable = false, unique = true, length = 255)
    private String dedupeKey;
    @Column(nullable = false)
    private Instant detectedAt = Instant.now();
    private UUID createdBy;
    private UUID handledBy;
    private Instant handledAt;
    @Column(length = 2000)
    private String resolutionNote;
}
