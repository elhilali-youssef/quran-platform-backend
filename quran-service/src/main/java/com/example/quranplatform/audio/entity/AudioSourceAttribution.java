package com.example.quranplatform.audio.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audio_source_attributions")
@Getter @Setter @NoArgsConstructor
public class AudioSourceAttribution extends BaseEntity {
    @Column(nullable = false, length = 200)
    private String sourceName;
    @Column(length = 1000)
    private String sourceUrl;
    @Column(nullable = false, length = 200)
    private String licenseName;
    @Column(length = 1000)
    private String licenseUrl;
    @Column(nullable = false, length = 2000)
    private String attributionText;
    @Column(length = 2000)
    private String notes;
    @Column(nullable = false)
    private UUID createdBy;
    private UUID verifiedBy;
    private Instant verifiedAt;
}
