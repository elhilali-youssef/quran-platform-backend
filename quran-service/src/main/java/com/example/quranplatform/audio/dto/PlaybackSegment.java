package com.example.quranplatform.audio.dto;

public record PlaybackSegment(int ayahNumber, String url, long startOffsetMs, long endOffsetMs, long durationMs, String assetId) {}
