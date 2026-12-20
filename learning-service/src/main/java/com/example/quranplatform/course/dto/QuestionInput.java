package com.example.quranplatform.course.dto;

import com.example.quranplatform.course.entity.QuizQuestionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record QuestionInput(@NotNull QuizQuestionType type, @NotBlank @Size(max = 2000) String prompt,
                            @Size(max = 10) List<@Size(max = 500) String> options, Object correctAnswer,
                            @Min(1) @Max(100) Integer points) {}
