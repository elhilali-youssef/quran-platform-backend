package com.example.quranplatform.quran.dto;

import java.time.Instant;
import java.util.UUID;

public record ReadingPositionDto(UUID editionId, int surahNumber, int ayahNumber, Integer pageNumber, Instant updatedAt) {}
