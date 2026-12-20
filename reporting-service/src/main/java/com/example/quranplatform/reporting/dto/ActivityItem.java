package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record ActivityItem(String type, UUID id, UUID groupId, String title, Instant occurredAt) {}
