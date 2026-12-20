package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.Size;

public record UpdateCourseRequest(@Size(max = 250) String title, @Size(max = 4000) String description) {}
