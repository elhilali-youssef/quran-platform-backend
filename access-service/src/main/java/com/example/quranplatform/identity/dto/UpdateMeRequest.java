package com.example.quranplatform.identity.dto;

import jakarta.validation.constraints.Size;

public record UpdateMeRequest(
        @Size(max = 200) String fullName,
        @Size(max = 40) String phone,
        @Size(max = 10) String preferredLanguage,
        @Size(max = 64) String timezone) {}
