package com.example.quranplatform.audio.dto;

import java.util.List;
import java.util.UUID;

public record PlaybackPlan(UUID editionId, UUID reciterId, int surahNumber, int fromAyah, int toAyah,
                           boolean complete, List<Integer> missingAyahs, List<PlaybackSegment> segments,
                           long totalDurationMs, PlaybackSegment nextSegment) {}
