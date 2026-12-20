package com.example.quranplatform.recitation.entity;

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
@Table(name = "correction_status_history", indexes = {
        @Index(name = "idx_correction_history_correction", columnList = "correction_id, created_at")
})
@Getter @Setter @NoArgsConstructor
public class CorrectionStatusHistory extends BaseEntity {
    @Column(nullable = false)
    private UUID correctionId;
    @Column(length = 30)
    private String fromStatus;
    @Column(nullable = false, length = 30)
    private String toStatus;
    @Column(nullable = false)
    private UUID changedBy;
    @Column(columnDefinition = "text")
    private String note;
}
