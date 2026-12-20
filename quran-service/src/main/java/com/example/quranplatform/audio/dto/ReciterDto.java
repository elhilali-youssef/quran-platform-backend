package com.example.quranplatform.audio.dto;

import java.util.UUID;

public record ReciterDto(UUID id, String code, String nameAr, String nameEn, String description, boolean active) {}
