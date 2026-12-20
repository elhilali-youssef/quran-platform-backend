package com.example.quranplatform.session.entity;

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
@Table(name = "session_change_history")
@Getter @Setter @NoArgsConstructor
public class SessionChangeHistory extends BaseEntity {
    @Column(nullable = false)
    private UUID sessionId;
    @Column(nullable = false)
    private UUID changedBy;
    @Column(nullable = false, length = 40)
    private String changeType;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String beforeJson;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String afterJson;
    @Column(length = 1000)
    private String reason;
}
