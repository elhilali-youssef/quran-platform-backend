package com.example.quranplatform.recitation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateCorrectionRequest(@NotNull UUID studentId, UUID ayahId, UUID editionId, Integer surahNumber,
                                      Integer ayahNumber, Integer rangeEndSurahNumber, Integer rangeEndAyahNumber,
                                      UUID tajweedRuleId, @NotBlank @Size(max = 4000) String observation,
                                      @Size(max = 4000) String explanation, @Size(max = 4000) String practiceRecommendation) {}
