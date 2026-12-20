package com.example.quranplatform.common.audit;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "audit_events")
@Getter @Setter @NoArgsConstructor
public class AuditEvent extends BaseEntity {
    private UUID actorId;
    @Column(length = 255)
    private String actorSubject;
    @Column(nullable = false, length = 120)
    private String action;
    @Column(nullable = false, length = 100)
    private String targetType;
    @Column(length = 255)
    private String targetId;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String beforeJson;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String afterJson;
    @Column(length = 1000)
    private String reason;
    @Column(length = 100)
    private String correlationId;
    @Column(length = 100)
    private String ipAddress;
}
