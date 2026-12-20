package com.example.quranplatform.notification.client;

import java.util.Map;

public final class NotificationDtos {
    private NotificationDtos() {}
    public record NotificationStats(long notificationsTotal, Map<String, Long> deliveryAttemptsByStatus) {}
}
