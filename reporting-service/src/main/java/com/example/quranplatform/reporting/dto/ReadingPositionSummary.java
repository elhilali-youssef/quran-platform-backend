package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record ReadingPositionSummary(UUID editionId, int surahNumber, int ayahNumber, Integer pageNumber, Instant updatedAt) {}
