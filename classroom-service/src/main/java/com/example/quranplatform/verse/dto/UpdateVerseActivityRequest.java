package com.example.quranplatform.verse.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record UpdateVerseActivityRequest(UUID ayahId, @Size(max = 10000) String speechText, @Size(max = 10000) String reflectionText,
                                         String activityType,
                                         @Size(max = 20) List<@Valid VerseDefinition> definitions,
                                         @Size(max = 20) List<@Valid VerseSection> sections) {}
