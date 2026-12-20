package com.example.quranplatform.course.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "course_modules", indexes = {
        @Index(name = "idx_course_modules_version", columnList = "course_version_id, order_index")
})
@Getter @Setter @NoArgsConstructor
public class CourseModule extends BaseEntity {
    @Column(nullable = false)
    private UUID courseVersionId;
    @Column(nullable = false, length = 250)
    private String title;
    @Column(nullable = false)
    private int orderIndex;
}
