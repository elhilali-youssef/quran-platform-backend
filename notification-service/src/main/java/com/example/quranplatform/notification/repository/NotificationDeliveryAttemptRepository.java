package com.example.quranplatform.notification.repository;

import com.example.quranplatform.notification.entity.NotificationChannel;
import com.example.quranplatform.notification.entity.NotificationDeliveryAttempt;
import com.example.quranplatform.notification.entity.NotificationDeliveryStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationDeliveryAttemptRepository extends JpaRepository<NotificationDeliveryAttempt, UUID> {
    List<NotificationDeliveryAttempt> findByNotificationIdOrderByAttemptedAtAsc(UUID notificationId);
    boolean existsByNotificationIdAndChannelAndStatus(UUID notificationId, NotificationChannel channel, NotificationDeliveryStatus status);
    long countByNotificationIdAndChannel(UUID notificationId, NotificationChannel channel);
    long countByStatus(NotificationDeliveryStatus status);
}
