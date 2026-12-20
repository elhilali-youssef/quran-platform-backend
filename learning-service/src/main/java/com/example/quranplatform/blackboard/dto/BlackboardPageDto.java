package com.example.quranplatform.blackboard.dto;

import java.time.Instant;
import java.util.UUID;

public record BlackboardPageDto(UUID id, int orderIndex, String title, int currentVersionNumber, UUID currentVersionId,
                      UUID currentVersionCreatedBy, Instant currentVersionCreatedAt, String previewObjectKey) {}
