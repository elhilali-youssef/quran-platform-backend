package com.example.quranplatform.notification.service;

import com.example.quranplatform.access.client.AccessDtos;
import com.example.quranplatform.notification.entity.Notification;
import com.example.quranplatform.notification.entity.NotificationChannel;
import com.example.quranplatform.notification.entity.NotificationDeliveryStatus;
import com.example.quranplatform.notification.entity.NotificationType;

public interface NotificationChannelAdapter {
    NotificationChannel channel();

    DeliveryOutcome send(AccessDtos.UserContact recipient, Notification notification, NotificationType type);

    record DeliveryOutcome(NotificationDeliveryStatus status, String providerReference, String errorMessage) {
        public static DeliveryOutcome sent(String providerReference) {
            return new DeliveryOutcome(NotificationDeliveryStatus.SENT, providerReference, null);
        }
        public static DeliveryOutcome skipped(String reason) {
            return new DeliveryOutcome(NotificationDeliveryStatus.SKIPPED, null, reason);
        }
        public static DeliveryOutcome failed(String error) {
            return new DeliveryOutcome(NotificationDeliveryStatus.FAILED, null, error);
        }
        public boolean retryable() { return status == NotificationDeliveryStatus.FAILED; }
    }
}
