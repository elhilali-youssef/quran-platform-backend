package com.example.quranplatform.quran.dto;

import java.util.UUID;

public record AyahDto(UUID id, UUID editionId, int surahNumber, int ayahNumber, String text, Integer juz,
                      Integer pageStart, Integer pageEnd, Integer lineStart, Integer lineEnd) {}
