package com.example.quranplatform.verse.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "verse_activity_status_history", indexes = {
        @Index(name = "idx_verse_history_activity", columnList = "activity_id, created_at")
})
@Getter @Setter @NoArgsConstructor
public class VerseActivityStatusHistory extends BaseEntity {
    @Column(nullable = false)
    private UUID activityId;
    @Column(length = 30)
    private String fromStatus;
    @Column(nullable = false, length = 30)
    private String toStatus;
    @Column(nullable = false)
    private UUID changedBy;
    @Column(length = 2000)
    private String note;
}
