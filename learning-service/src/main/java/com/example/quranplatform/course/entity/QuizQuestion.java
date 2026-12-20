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
@Table(name = "quiz_questions", indexes = {
        @Index(name = "idx_quiz_questions_quiz", columnList = "quiz_id, order_index")
})
@Getter @Setter @NoArgsConstructor
public class QuizQuestion extends BaseEntity {
    @Column(nullable = false)
    private UUID quizId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private QuizQuestionType type;
    @Column(nullable = false, length = 2000)
    private String prompt;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String optionsJson;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String correctAnswerJson;
    @Column(nullable = false)
    private int points = 1;
    @Column(nullable = false)
    private int orderIndex;
    @Column(nullable = false)
    private boolean teacherReviewed;
}
