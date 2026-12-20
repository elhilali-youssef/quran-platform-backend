package com.example.quranplatform.audio.dto;

import jakarta.validation.constraints.Size;

public record VerifyRequest(boolean approved, @Size(max = 1000) String notes) {}
