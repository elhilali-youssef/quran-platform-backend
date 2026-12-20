package com.example.quranplatform.session.dto;

import jakarta.validation.constraints.NotBlank;

public record SummaryRequest(@NotBlank String summaryText, String lessonNotes) {}
