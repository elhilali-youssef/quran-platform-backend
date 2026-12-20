package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

public record ReviewAttemptRequest(List<AnswerReview> reviews, @Size(max = 2000) String feedback) {}
