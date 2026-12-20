package com.example.quranplatform.quran.dto;

import java.util.UUID;

public record SurahDto(UUID id, UUID editionId, int surahNumber, String nameAr, String nameEn, int ayahCount) {}
