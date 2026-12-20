package com.example.quranplatform.notification.dto;

import com.example.quranplatform.notification.entity.NotificationChannel;
import com.example.quranplatform.notification.entity.NotificationType;
import jakarta.validation.constraints.NotNull;

public record PreferenceInput(@NotNull NotificationType notificationType, @NotNull NotificationChannel channel,
                              boolean enabled, boolean consentGiven) {}
