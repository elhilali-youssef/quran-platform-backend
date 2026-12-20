package com.example.quranplatform.quran.dto;

import java.util.List;
import java.util.UUID;

public record PageAyahDto(UUID ayahId, int surahNumber, int ayahNumber, String text, List<RegionDto> regions) {}
