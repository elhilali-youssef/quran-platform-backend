package com.example.quranplatform.course.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "course_templates")
@Getter @Setter @NoArgsConstructor
public class CourseTemplate extends BaseEntity {
    @Column(nullable = false, unique = true, length = 100)
    private String templateKey;
    @Column(nullable = false, length = 250)
    private String title;
    @Column(length = 2000)
    private String description;
    @Column(nullable = false, length = 60)
    private String category;
    @Column(nullable = false, length = 30)
    private String level;
    @Column(nullable = false, length = 10)
    private String locale = "ar";
    @Column(length = 500)
    private String thumbnailKey;
    @Column(nullable = false)
    private int schemaVersion = 1;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String defaultContentJson = "{}";
    @Column(nullable = false)
    private boolean system;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CourseTemplateStatus status = CourseTemplateStatus.ACTIVE;
    private UUID createdBy;
}
