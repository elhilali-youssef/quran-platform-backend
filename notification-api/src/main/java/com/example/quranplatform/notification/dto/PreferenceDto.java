package com.example.quranplatform.notification.dto;

public record PreferenceDto(String notificationType, String channel, boolean enabled, boolean consentGiven) {}
