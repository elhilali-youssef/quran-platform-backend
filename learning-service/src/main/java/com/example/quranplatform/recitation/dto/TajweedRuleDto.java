package com.example.quranplatform.recitation.dto;

import java.util.UUID;

public record TajweedRuleDto(UUID id, String code, String nameAr, String nameEn, String nameFr, String description,
                             UUID parentId, String category, boolean active, String taxonomyVersion, int sortOrder) {}
