package com.example.quranplatform.resource.entity;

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

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "resources", indexes = {
        @Index(name = "idx_resources_group_purpose", columnList = "group_id, purpose, status"),
        @Index(name = "idx_resources_owner", columnList = "owner_id")
})
@Getter @Setter @NoArgsConstructor
public class Resource extends BaseEntity {
    @Column(nullable = false)
    private UUID ownerId;
    private UUID groupId;
    @Column(nullable = false, length = 40)
    @Enumerated(EnumType.STRING)
    private ResourcePurpose purpose = ResourcePurpose.GENERAL;
    @Column(nullable = false, length = 250)
    private String title;
    @Column(length = 2000)
    private String description;
    @Column(nullable = false, length = 300)
    private String originalFilename;
    @Column(nullable = false, length = 150)
    private String contentType;
    @Column(nullable = false)
    private long sizeBytes;
    @Column(length = 64)
    private String checksumSha256;
    @Column(nullable = false, unique = true, length = 500)
    private String objectKey;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ResourceStatus status = ResourceStatus.AWAITING_UPLOAD;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ScanStatus scanStatus = ScanStatus.NOT_STARTED;
    @Column(length = 1000)
    private String scanDetail;
    @Column(nullable = false)
    private UUID createdBy;
    private Instant uploadExpiresAt;
    private Instant uploadConfirmedAt;
    private Instant uploadedAt;
    private Instant scanStartedAt;
    private Instant scannedAt;
}
