package com.example.quranplatform.notification.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "notification_preferences", uniqueConstraints = {
        @UniqueConstraint(name = "uq_notification_pref", columnNames = {"user_id", "notification_type", "channel"})
}, indexes = {
        @Index(name = "idx_notification_prefs_user", columnList = "user_id")
})
@Getter @Setter @NoArgsConstructor
public class NotificationPreference extends BaseEntity {
    @Column(nullable = false)
    private UUID userId;
    @Column(nullable = false, length = 60)
    private String notificationType;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationChannel channel;
    @Column(nullable = false)
    private boolean enabled;
    @Column(nullable = false)
    private boolean consentGiven;
}
