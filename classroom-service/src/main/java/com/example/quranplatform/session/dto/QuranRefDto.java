package com.example.quranplatform.session.dto;

import java.util.UUID;

public record QuranRefDto(UUID id, UUID ayahId, UUID editionId, int surahNumber, int ayahNumber, String note) {}
