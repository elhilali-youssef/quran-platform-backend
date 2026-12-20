package com.example.quranplatform.course.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record TemplateDto(UUID id, String templateKey, String title, String description, String category, String level,
                          String locale, String thumbnailKey, int schemaVersion, Map<String, Object> defaultContent,
                          boolean system, String status, UUID createdBy, java.time.Instant createdAt) {}
