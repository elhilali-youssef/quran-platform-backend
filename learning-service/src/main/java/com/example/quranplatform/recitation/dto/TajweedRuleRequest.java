package com.example.quranplatform.recitation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record TajweedRuleRequest(@NotBlank @Size(max = 80) String code, @NotBlank @Size(max = 200) String nameAr,
                                 @Size(max = 200) String nameEn, @Size(max = 200) String nameFr,
                                 @Size(max = 2000) String description, UUID parentId, @Size(max = 80) String category,
                                 Boolean active, @Size(max = 20) String taxonomyVersion, Integer sortOrder) {}
