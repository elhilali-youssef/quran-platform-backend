package com.example.quranplatform.blackboard.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BoardDetailDto(UUID id, UUID sessionId, UUID groupId, String title, UUID ownerId, String visibility,
                             String status, UUID createdBy, boolean canEdit, List<BlackboardPageDto> pages,
                             Instant createdAt, Instant updatedAt) {}
