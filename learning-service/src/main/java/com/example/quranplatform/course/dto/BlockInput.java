package com.example.quranplatform.course.dto;

import java.util.Map;
import java.util.UUID;

public record BlockInput(UUID id, String type, Integer schemaVersion, Map<String, Object> content, Map<String, Object> settings) {}
