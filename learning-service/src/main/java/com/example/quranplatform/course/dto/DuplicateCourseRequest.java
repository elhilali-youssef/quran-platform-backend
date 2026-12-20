package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record DuplicateCourseRequest(@NotNull UUID targetGroupId, @NotBlank @Size(max = 250) String title) {}
