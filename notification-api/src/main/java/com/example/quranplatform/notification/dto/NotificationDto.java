package com.example.quranplatform.notification.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record NotificationDto(UUID id, String type, String title, String body, Map<String, Object> data,
                              boolean read, Instant readAt, Instant createdAt) {}
