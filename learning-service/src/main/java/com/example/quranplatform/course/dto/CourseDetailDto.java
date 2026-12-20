package com.example.quranplatform.course.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CourseDetailDto(UUID id, String title, String description, UUID ownerId, String scopeType, UUID groupId,
                              String status, UUID viewedVersionId, Integer viewedVersionNumber, String viewedVersionStatus,
                              List<UUID> assignedGroupIds, boolean canEdit, List<ModuleDto> modules,
                              Instant createdAt, Instant updatedAt) {}
