package com.example.quranplatform.course.dto;

import java.util.List;
import java.util.UUID;

public record ModuleDto(UUID id, String title, int orderIndex, List<LessonSummaryDto> lessons) {}
