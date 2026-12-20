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
@Table(name = "quiz_answers", indexes = {
        @Index(name = "idx_quiz_answers_attempt", columnList = "attempt_id")
})
@Getter @Setter @NoArgsConstructor
public class QuizAnswer extends BaseEntity {
    @Column(nullable = false)
    private UUID attemptId;
    @Column(nullable = false)
    private UUID questionId;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String responseJson;
    private Boolean correct;
    private Integer awardedPoints;
    @Column(length = 2000)
    private String feedback;
}
