package com.example.quranplatform.session.dto;

import java.time.Instant;
import java.util.UUID;

public record CorrectionItem(UUID id, UUID studentId, int surahNumber, int ayahNumber, UUID tajweedRuleId,
                             String status, Instant publishedAt) {}
