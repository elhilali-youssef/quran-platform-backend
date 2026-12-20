package com.example.quranplatform.course.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record BookmarkDto(UUID id, UUID lessonId, UUID blockId, String label, Map<String, Object> lastLocation, Instant createdAt) {}
