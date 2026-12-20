package com.example.quranplatform.course.dto;

import java.util.List;
import java.util.UUID;

public record LessonDetailDto(UUID id, UUID courseId, UUID moduleId, UUID versionId, String versionStatus, String title,
                              Integer durationMinutes, List<String> objectives, int orderIndex, long contentVersion,
                              List<BlockDto> blocks, UUID quizId, boolean canEdit) {}
