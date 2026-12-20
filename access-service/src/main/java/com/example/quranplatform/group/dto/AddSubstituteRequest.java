package com.example.quranplatform.group.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record AddSubstituteRequest(@NotNull UUID userId, @NotNull LocalDate validFrom, @NotNull LocalDate validUntil) {}
