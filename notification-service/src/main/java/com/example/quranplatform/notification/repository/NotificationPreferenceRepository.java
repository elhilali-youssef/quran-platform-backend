package com.example.quranplatform.notification.repository;

import com.example.quranplatform.notification.entity.NotificationChannel;
import com.example.quranplatform.notification.entity.NotificationPreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, UUID> {
    List<NotificationPreference> findByUserId(UUID userId);
    Optional<NotificationPreference> findByUserIdAndNotificationTypeAndChannel(UUID userId, String notificationType, NotificationChannel channel);
}
