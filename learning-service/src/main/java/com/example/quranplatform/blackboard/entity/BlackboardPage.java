package com.example.quranplatform.blackboard.entity;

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
@Table(name = "blackboard_pages", indexes = {
        @Index(name = "idx_blackboard_pages_board", columnList = "board_id, order_index")
})
@Getter @Setter @NoArgsConstructor
public class BlackboardPage extends BaseEntity {
    @Column(nullable = false)
    private UUID boardId;
    @Column(nullable = false)
    private int orderIndex;
    @Column(nullable = false, length = 250)
    private String title;
    @Column(nullable = false)
    private int currentVersionNumber = 0;
    private UUID currentVersionId;
    private UUID currentVersionCreatedBy;
    private java.time.Instant currentVersionCreatedAt;
}
