package com.example.quranplatform.quran.dto;

import java.util.UUID;

public record AyahInfo(UUID id, UUID editionId, int surahNumber, int ayahNumber, String text, Integer pageStart, Integer pageEnd, Integer juz) {}
