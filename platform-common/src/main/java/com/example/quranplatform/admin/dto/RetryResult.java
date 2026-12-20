package com.example.quranplatform.admin.dto;

import java.time.Instant;
import java.util.UUID;

public record RetryResult(UUID id, String status, int attempts, Instant availableAt) {}
