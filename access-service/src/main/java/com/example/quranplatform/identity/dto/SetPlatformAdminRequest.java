package com.example.quranplatform.identity.dto;

import jakarta.validation.constraints.Size;

public record SetPlatformAdminRequest(boolean platformAdmin, @Size(max = 500) String reason) {}
