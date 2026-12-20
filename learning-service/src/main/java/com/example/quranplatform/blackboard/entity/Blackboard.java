package com.example.quranplatform.blackboard.entity;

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

import java.util.UUID;

@Entity
@Table(name = "blackboards", indexes = {
        @Index(name = "idx_blackboards_session", columnList = "session_id")
})
@Getter @Setter @NoArgsConstructor
public class Blackboard extends BaseEntity {
    @Column(nullable = false)
    private UUID sessionId;
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false, length = 250)
    private String title;
    @Column(nullable = false)
    private UUID ownerId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BlackboardVisibility visibility = BlackboardVisibility.CLASS;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BlackboardStatus status = BlackboardStatus.ACTIVE;
    @Column(nullable = false)
    private UUID createdBy;
}
