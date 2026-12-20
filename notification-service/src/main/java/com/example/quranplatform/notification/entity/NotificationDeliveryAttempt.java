package com.example.quranplatform.notification.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_delivery_attempts", indexes = {
        @Index(name = "idx_delivery_attempts_notification", columnList = "notification_id, channel"),
        @Index(name = "idx_delivery_attempts_user", columnList = "user_id, created_at")
})
@Getter @Setter @NoArgsConstructor
public class NotificationDeliveryAttempt extends BaseEntity {
    @Column(nullable = false)
    private UUID notificationId;
    @Column(nullable = false)
    private UUID userId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationChannel channel;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationDeliveryStatus status;
    private int attemptNumber;
    @Column(length = 255)
    private String providerReference;
    @Column(length = 1000)
    private String errorMessage;
    private Instant attemptedAt = Instant.now();
}
