package com.example.quranplatform.quran.dto;

import java.util.UUID;

public record ReadingPositionRequest(UUID editionId, int surahNumber, int ayahNumber, Integer pageNumber) {}
