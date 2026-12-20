package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record ProgressRequest(@NotNull @Min(0) @Max(100) Integer progressPercent, String status,
                              Map<String, Object> lastLocation) {}
