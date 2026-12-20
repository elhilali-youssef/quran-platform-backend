package com.example.quranplatform.session.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record QuranRefRequest(@NotNull UUID editionId, int surahNumber, int ayahNumber, @Size(max = 1000) String note) {}
