package com.example.quranplatform.course.entity;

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

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "course_versions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_course_version_number", columnNames = {"course_id", "version_number"})
})
@Getter @Setter @NoArgsConstructor
public class CourseVersion extends BaseEntity {
    @Column(nullable = false)
    private UUID courseId;
    @Column(nullable = false)
    private int versionNumber;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VersionStatus status = VersionStatus.DRAFT;
    private Instant publishedAt;
    private UUID publishedBy;
    @Column(nullable = false)
    private UUID createdBy;
    @Column(nullable = false)
    private int contentSchemaVersion = 1;
}
