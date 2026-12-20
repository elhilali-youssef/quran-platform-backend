package com.example.quranplatform.verse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** An optional section of the student's presentation for the verse activity. */
public record VerseSection(@NotBlank @Size(max = 250) String title,
                           @NotBlank @Size(max = 10000) String content) {}
