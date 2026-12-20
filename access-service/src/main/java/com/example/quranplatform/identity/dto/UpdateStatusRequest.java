package com.example.quranplatform.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateStatusRequest(@NotBlank String status, @Size(max = 500) String reason) {}
