package com.example.quranplatform.resource.entity;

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
@Table(name = "resource_attachments", indexes = {
        @Index(name = "idx_resource_attachments_target", columnList = "target_type, target_id"),
        @Index(name = "idx_resource_attachments_resource", columnList = "resource_id")
})
@Getter @Setter @NoArgsConstructor
public class ResourceAttachment extends BaseEntity {
    @Column(nullable = false)
    private UUID resourceId;
    @Column(nullable = false, length = 60)
    private String targetType;
    @Column(nullable = false)
    private UUID targetId;
    @Column(nullable = false)
    private UUID attachedBy;
}
