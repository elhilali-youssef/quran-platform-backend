package com.example.quranplatform.audio.dto;

import java.util.UUID;

public record SegmentDto(UUID id, int ayahNumber, long startOffsetMs, long endOffsetMs, String url) {}
