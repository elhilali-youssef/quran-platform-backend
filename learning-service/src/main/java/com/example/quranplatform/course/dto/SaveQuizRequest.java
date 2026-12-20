package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SaveQuizRequest(@NotBlank @Size(max = 250) String title, @Min(0) @Max(100) Integer passingScorePercent,
                              @NotEmpty @Size(max = 100) List<@NotNull QuestionInput> questions) {}
