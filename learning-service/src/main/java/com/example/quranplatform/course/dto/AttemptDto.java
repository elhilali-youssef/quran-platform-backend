package com.example.quranplatform.course.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AttemptDto(UUID id, UUID quizId, UUID lessonId, UUID studentId, String status, int score, int maxScore,
                         int autoScore, int scorePercent, Instant submittedAt, UUID reviewedBy, Instant reviewedAt,
                         String feedback, List<AnswerDto> answers) {}
