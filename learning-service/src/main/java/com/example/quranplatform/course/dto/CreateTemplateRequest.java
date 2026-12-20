package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record CreateTemplateRequest(@NotBlank @Size(max = 250) String title, @Size(max = 2000) String description,
                                    @NotBlank @Size(max = 60) String category, @NotBlank @Size(max = 30) String level,
                                    @Size(max = 10) String locale, @Size(max = 500) String thumbnailKey,
                                    @NotBlank Map<String, Object> defaultContent) {}
