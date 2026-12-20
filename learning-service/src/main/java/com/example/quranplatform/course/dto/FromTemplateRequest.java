package com.example.quranplatform.course.dto;

import com.example.quranplatform.course.entity.CourseScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record FromTemplateRequest(@NotNull UUID templateId, @NotBlank @Size(max = 250) String title,
                                  @Size(max = 4000) String description, @NotNull CourseScope scope,
                                  List<UUID> groupIds) {}
