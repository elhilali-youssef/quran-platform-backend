package com.example.quranplatform.course.entity;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "courses", indexes = {
        @Index(name = "idx_courses_group", columnList = "group_id, status"),
        @Index(name = "idx_courses_owner", columnList = "owner_id")
})
@Getter @Setter @NoArgsConstructor
public class Course extends BaseEntity {
    @Column(nullable = false, length = 250)
    private String title;
    @Column(length = 4000)
    private String description;
    @Column(nullable = false)
    private UUID ownerId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CourseScope scopeType = CourseScope.GROUP;
    private UUID groupId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CourseStatus status = CourseStatus.DRAFT;
    private UUID currentVersionId;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String metadataJson;
    @Column(nullable = false)
    private UUID createdBy;
    private UUID sourceTemplateId;
}
