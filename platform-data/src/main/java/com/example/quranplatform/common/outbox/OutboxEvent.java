package com.example.quranplatform.common.outbox;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "outbox_events", indexes = {
        @Index(name = "idx_outbox_status_available", columnList = "status, available_at"),
        @Index(name = "idx_outbox_aggregate", columnList = "aggregate_type, aggregate_id")
})
@Getter @Setter @NoArgsConstructor
public class OutboxEvent extends BaseEntity {
    @Column(nullable = false, length = 120)
    private String aggregateType;
    @Column(nullable = false, length = 120)
    private String aggregateId;
    @Column(nullable = false, length = 80)
    private String eventType;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String payloadJson;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OutboxStatus status = OutboxStatus.PENDING;
    @Column(nullable = false)
    private int attempts;
    @Column(nullable = false, unique = true, length = 255)
    private String idempotencyKey;
    @Column(nullable = false)
    private Instant availableAt;
    private Instant processedAt;
    @Column(length = 2000)
    private String lastError;
}
