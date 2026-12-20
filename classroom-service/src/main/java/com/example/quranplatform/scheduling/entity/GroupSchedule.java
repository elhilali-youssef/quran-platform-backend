package com.example.quranplatform.scheduling.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "group_schedules", uniqueConstraints = {
        @UniqueConstraint(name = "uq_group_schedule_identity", columnNames = {"group_id", "day_of_week", "start_time", "effective_from"})
})
@Getter @Setter @NoArgsConstructor
public class GroupSchedule extends BaseEntity {
    @Column(nullable = false)
    private UUID groupId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DayOfWeek dayOfWeek;
    @Column(nullable = false)
    private LocalTime startTime;
    @Column(nullable = false)
    private LocalTime endTime;
    @Column(nullable = false, length = 64)
    private String timezone;
    @Column(length = 500)
    private String meetUrl;
    private LocalDate effectiveFrom;
    private LocalDate effectiveUntil;
    @Column(nullable = false)
    private boolean active = true;
    @Column(length = 300)
    private String defaultTopic;
    @Column(nullable = false)
    private UUID createdBy;
}
