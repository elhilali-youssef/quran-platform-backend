package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateLessonRequest(@NotBlank @Size(max = 250) String title, @Min(1) Integer durationMinutes,
                                  @Size(max = 20) List<@Size(max = 300) String> objectives) {}
