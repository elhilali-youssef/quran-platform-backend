package com.example.quranplatform.notification.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications", indexes = {
        @Index(name = "idx_notifications_user_read_created", columnList = "user_id, read_at, created_at"),
        @Index(name = "idx_notifications_user_created", columnList = "user_id, created_at")
})
@Getter @Setter @NoArgsConstructor
public class Notification extends BaseEntity {
    @Column(nullable = false)
    private UUID userId;
    @Column(nullable = false, length = 60)
    private String type;
    @Column(nullable = false, length = 250)
    private String title;
    @Column(nullable = false, length = 2000)
    private String body;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String dataJson;
    @Column(nullable = false, unique = true, length = 255)
    private String idempotencyKey;
    @Column(nullable = false)
    private boolean inAppVisible = true;
    private Instant readAt;
}
