package com.example.quranplatform.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record DeliveryAttemptDto(UUID id, String channel, String status, int attemptNumber, String providerReference,
                                 String errorMessage, Instant attemptedAt) {}
