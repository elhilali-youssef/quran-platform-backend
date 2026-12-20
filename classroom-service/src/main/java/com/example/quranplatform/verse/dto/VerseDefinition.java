package com.example.quranplatform.verse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A word/phrase definition the student optionally adds to their verse activity. */
public record VerseDefinition(@NotBlank @Size(max = 200) String term,
                              @NotBlank @Size(max = 2000) String meaning) {}
