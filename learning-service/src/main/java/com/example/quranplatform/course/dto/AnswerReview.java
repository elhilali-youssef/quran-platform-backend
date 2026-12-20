package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AnswerReview(@NotNull UUID answerId, @Min(0) int awardedPoints, @Size(max = 2000) String feedback) {}
