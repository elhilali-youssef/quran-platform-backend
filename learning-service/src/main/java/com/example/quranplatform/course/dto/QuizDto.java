package com.example.quranplatform.course.dto;

import java.util.List;
import java.util.UUID;

public record QuizDto(UUID id, UUID lessonId, String title, int passingScorePercent, int maxScore, List<QuestionDto> questions) {}
