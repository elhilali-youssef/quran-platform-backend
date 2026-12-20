package com.example.quranplatform.admin.dto;

import java.util.Map;

public record OutboxSummary(Map<String, Long> counts) {}
