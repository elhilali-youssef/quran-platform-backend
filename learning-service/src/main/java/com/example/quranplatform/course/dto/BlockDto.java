package com.example.quranplatform.course.dto;

import java.util.Map;
import java.util.UUID;

public record BlockDto(UUID id, int orderIndex, String type, int schemaVersion, Map<String, Object> content, Map<String, Object> settings) {}
