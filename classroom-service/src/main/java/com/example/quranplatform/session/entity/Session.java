package com.example.quranplatform.session.entity;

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
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "sessions", indexes = {
        @Index(name = "idx_sessions_group_scheduled", columnList = "group_id, scheduled_start_at"),
        @Index(name = "idx_sessions_scheduled", columnList = "scheduled_start_at, status")
})
@Getter @Setter @NoArgsConstructor
public class Session extends BaseEntity {
    @Column(nullable = false)
    private UUID groupId;
    private UUID scheduleId;
    @Column(nullable = false)
    private Instant scheduledStartAt;
    @Column(nullable = false)
    private Instant scheduledEndAt;
    @Column(nullable = false, length = 64)
    private String timezone;
    @Column(length = 300)
    private String topic;
    @Column(length = 4000)
    private String objectives;
    @Column(length = 500)
    private String meetUrl;
    @Column(length = 255)
    private String meetSpaceResourceName;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status = SessionStatus.PLANNED;
    private Instant publishedAt;
    private Instant cancelledAt;
    @Column(length = 1000)
    private String cancellationReason;
    @Column(nullable = false)
    private UUID createdBy;
    @Column(unique = true, length = 255)
    private String generationKey;
    @Column(nullable = false)
    private boolean verseActivityEnabled = false;
    private Instant verseActivityDeadline;
    private Instant attendanceFinalizedAt;
    private UUID attendanceFinalizedBy;

    public LocalDate scheduledLocalDate() {
        return scheduledStartAt.atZone(java.time.ZoneId.of(timezone)).toLocalDate();
    }
}
