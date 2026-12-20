package com.example.quranplatform.course.dto;

import java.util.List;
import java.util.UUID;

public record QuestionDto(UUID id, String type, String prompt, List<String> options, Object correctAnswer,
                          Integer points, int orderIndex, boolean teacherReviewed) {}
