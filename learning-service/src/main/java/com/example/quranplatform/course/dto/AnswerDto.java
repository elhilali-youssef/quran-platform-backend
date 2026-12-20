package com.example.quranplatform.course.dto;

import java.util.Map;
import java.util.UUID;

public record AnswerDto(UUID id, UUID questionId, Map<String, Object> response, Boolean correct, Integer awardedPoints,
                        Integer maxPoints, String feedback) {}
