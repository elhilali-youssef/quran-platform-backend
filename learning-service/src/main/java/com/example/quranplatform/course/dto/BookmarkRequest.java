package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.UUID;

public record BookmarkRequest(UUID blockId, @Size(max = 200) String label, Map<String, Object> lastLocation) {}
