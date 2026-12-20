package com.example.quranplatform.blackboard.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record BlackboardVersionDto(UUID id, UUID pageId, int versionNumber, Map<String, Object> document, String previewObjectKey,
                         UUID createdBy, Instant createdAt) {}
