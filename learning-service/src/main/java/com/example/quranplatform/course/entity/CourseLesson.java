package com.example.quranplatform.course.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "course_lessons", indexes = {
        @Index(name = "idx_course_lessons_module", columnList = "course_module_id, order_index"),
        @Index(name = "idx_course_lessons_course", columnList = "course_id")
})
@Getter @Setter @NoArgsConstructor
public class CourseLesson extends BaseEntity {
    @Column(nullable = false)
    private UUID courseModuleId;
    @Column(nullable = false)
    private UUID courseId;
    @Column(nullable = false, length = 250)
    private String title;
    private Integer durationMinutes;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String objectivesJson;
    @Column(nullable = false)
    private int orderIndex;
    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";
    /** Explicit content revision used for optimistic checks when replacing lesson blocks. */
    @Column(nullable = false)
    private long contentVersion = 0;
}
