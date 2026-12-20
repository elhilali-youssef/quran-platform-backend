package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record AnswerInput(@NotNull UUID questionId, List<Integer> selectedOptions, Boolean booleanAnswer, @Size(max = 4000) String textAnswer) {}
