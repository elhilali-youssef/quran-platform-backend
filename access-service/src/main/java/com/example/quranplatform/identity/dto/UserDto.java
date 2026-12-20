package com.example.quranplatform.identity.dto;

import java.util.UUID;

public record UserDto(UUID id, String email, String phone, String fullName, String preferredLanguage, String timezone, String status) {}
