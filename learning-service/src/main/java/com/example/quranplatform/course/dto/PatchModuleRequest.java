package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PatchModuleRequest(@NotBlank @Size(max = 250) String title) {}
