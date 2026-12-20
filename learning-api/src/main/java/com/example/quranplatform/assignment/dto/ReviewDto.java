package com.example.quranplatform.assignment.dto;

import java.time.Instant;
import java.util.UUID;

public record ReviewDto(UUID id, UUID reviewerId, String decision, String feedback, Integer score, Instant createdAt) {}
