package com.example.quranplatform.identity.dto;

import java.util.UUID;

public record UserSummary(UUID id, String fullName, String email, String preferredLanguage) {}
