package com.example.quranplatform.assignment.dto;

import com.example.quranplatform.assignment.entity.AssignmentSubmissionStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewSubmissionRequest(@NotNull AssignmentSubmissionStatus decision, @Size(max = 4000) String feedback,
                            @Min(0) @Max(100) Integer score) {}
