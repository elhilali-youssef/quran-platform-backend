package com.example.quranplatform.audio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AttributionRequest(@NotBlank @Size(max = 200) String sourceName, @Size(max = 1000) String sourceUrl,
                                 @NotBlank @Size(max = 200) String licenseName, @Size(max = 1000) String licenseUrl,
                                 @NotBlank @Size(max = 2000) String attributionText, @Size(max = 2000) String notes) {}
