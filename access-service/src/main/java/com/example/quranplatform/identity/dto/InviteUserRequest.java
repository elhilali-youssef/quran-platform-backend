package com.example.quranplatform.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InviteUserRequest(
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(max = 200) String fullName,
        @Size(max = 40) String phone,
        @Size(max = 10) String preferredLanguage,
        @Size(max = 64) String timezone,
        boolean platformAdmin) {}
