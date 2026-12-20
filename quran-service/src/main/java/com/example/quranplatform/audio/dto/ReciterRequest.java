package com.example.quranplatform.audio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReciterRequest(@NotBlank @Size(max = 80) String code, @NotBlank @Size(max = 200) String nameAr,
                             @NotBlank @Size(max = 200) String nameEn, @Size(max = 2000) String description) {}
