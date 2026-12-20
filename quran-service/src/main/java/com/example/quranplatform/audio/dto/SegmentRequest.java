package com.example.quranplatform.audio.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record SegmentRequest(@Min(1) int ayahNumber, @Min(0) long startOffsetMs, @Min(1) long endOffsetMs,
                             @Size(max = 1000) String segmentUrl) {}
