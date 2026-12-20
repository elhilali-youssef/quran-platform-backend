package com.example.quranplatform.course.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "quizzes", uniqueConstraints = {
        @UniqueConstraint(name = "uq_quiz_lesson", columnNames = {"lesson_id"})
})
@Getter @Setter @NoArgsConstructor
public class Quiz extends BaseEntity {
    @Column(nullable = false)
    private UUID lessonId;
    @Column(nullable = false)
    private UUID courseId;
    @Column(nullable = false, length = 250)
    private String title;
    @Column(nullable = false)
    private int passingScorePercent = 60;
    @Column(nullable = false)
    private UUID createdBy;
}
