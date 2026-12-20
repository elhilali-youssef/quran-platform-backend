package com.example.quranplatform.course.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CourseSummaryDto(UUID id, String title, String description, UUID ownerId, String scopeType, UUID groupId,
                               String status, UUID currentVersionId, Integer currentVersionNumber,
                               boolean hasDraftVersion, List<UUID> assignedGroupIds, Instant createdAt, Instant updatedAt) {}
