package com.example.quranplatform.notification.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.notification.dto.DeliveryAttemptDto;
import com.example.quranplatform.notification.dto.NotificationDto;
import com.example.quranplatform.notification.dto.PagedNotifications;
import com.example.quranplatform.notification.dto.PreferenceDto;
import com.example.quranplatform.notification.dto.PreferencesUpdateRequest;
import com.example.quranplatform.notification.entity.NotificationType;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface NotificationService {
    PagedNotifications list(CurrentUser actor, boolean unreadOnly, Pageable pageable);
    long unreadCount(CurrentUser actor);
    NotificationDto markRead(CurrentUser actor, UUID notificationId);
    Map<String, Object> markAllRead(CurrentUser actor);
    List<PreferenceDto> getPreferences(CurrentUser actor);
    List<PreferenceDto> putPreferences(CurrentUser actor, PreferencesUpdateRequest req);
    boolean notifyUser(UUID userId, NotificationType type, String title, String body, Map<String, Object> data, String idempotencyKey);
    List<DeliveryAttemptDto> deliveryAttempts(UUID notificationId);
}
