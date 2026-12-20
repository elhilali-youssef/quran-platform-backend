package com.example.quranplatform.group.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record TransferRequest(@NotNull UUID targetGroupId, LocalDate effectiveDate, @Size(max = 500) String reason) {}
