package com.example.quranplatform.blackboard.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "blackboard_versions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_blackboard_page_version", columnNames = {"page_id", "version_number"})
}, indexes = {
        @Index(name = "idx_blackboard_versions_page", columnList = "page_id, version_number")
})
@Getter @Setter @NoArgsConstructor
public class BlackboardVersion extends BaseEntity {
    @Column(nullable = false)
    private UUID pageId;
    @Column(nullable = false)
    private int versionNumber;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String documentJson;
    @Column(length = 500)
    private String previewObjectKey;
    @Column(nullable = false)
    private UUID createdBy;
}
