package com.example.quranplatform.recitation.dto;

import jakarta.validation.constraints.Size;

import java.util.UUID;

public record PatchCorrectionRequest(UUID ayahId, Integer rangeEndSurahNumber, Integer rangeEndAyahNumber,
                                     UUID tajweedRuleId, @Size(max = 4000) String observation,
                                     @Size(max = 4000) String explanation, @Size(max = 4000) String practiceRecommendation) {}
