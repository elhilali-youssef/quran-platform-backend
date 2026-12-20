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

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "quiz_attempts", indexes = {
        @Index(name = "idx_quiz_attempts_quiz_student", columnList = "quiz_id, student_id"),
        @Index(name = "idx_quiz_attempts_lesson", columnList = "lesson_id")
})
@Getter @Setter @NoArgsConstructor
public class QuizAttempt extends BaseEntity {
    @Column(nullable = false)
    private UUID quizId;
    @Column(nullable = false)
    private UUID lessonId;
    @Column(nullable = false)
    private UUID courseId;
    @Column(nullable = false)
    private UUID studentId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuizAttemptStatus status = QuizAttemptStatus.SUBMITTED;
    @Column(nullable = false)
    private int score = 0;
    @Column(nullable = false)
    private int maxScore;
    @Column(nullable = false)
    private int autoScore;
    private Instant submittedAt = Instant.now();
    private UUID reviewedBy;
    private Instant reviewedAt;
    @Column(length = 2000)
    private String feedback;
}
