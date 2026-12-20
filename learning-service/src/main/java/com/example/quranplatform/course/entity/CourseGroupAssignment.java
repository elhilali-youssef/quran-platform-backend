package com.example.quranplatform.course.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "course_group_assignments", uniqueConstraints = {
        @UniqueConstraint(name = "uq_course_version_group", columnNames = {"course_version_id", "group_id"})
}, indexes = {
        @Index(name = "idx_course_assignments_group", columnList = "group_id"),
        @Index(name = "idx_course_assignments_course", columnList = "course_id")
})
@Getter @Setter @NoArgsConstructor
public class CourseGroupAssignment extends BaseEntity {
    @Column(nullable = false)
    private UUID courseId;
    @Column(nullable = false)
    private UUID courseVersionId;
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private Instant assignedAt = Instant.now();
    @Column(nullable = false)
    private UUID assignedBy;
    private LocalDate availableFrom;
    private LocalDate availableUntil;

    public boolean availableOn(LocalDate date) {
        return (availableFrom == null || !date.isBefore(availableFrom)) && (availableUntil == null || !date.isAfter(availableUntil));
    }
}
