package com.example.quranplatform.audio.entity;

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
@Table(name = "audio_assets", indexes = {
        @Index(name = "idx_audio_assets_lookup", columnList = "edition_id, riwayah_id, surah_number, ayah_start, ayah_end"),
        @Index(name = "idx_audio_assets_reciter", columnList = "reciter_id, surah_number")
})
@Getter @Setter @NoArgsConstructor
public class AudioAsset extends BaseEntity {
    @Column(nullable = false)
    private UUID reciterId;
    private UUID editionId;
    @Column(nullable = false)
    private UUID riwayahId;
    @Column(nullable = false)
    private int surahNumber;
    @Column(nullable = false)
    private int ayahStart;
    @Column(nullable = false)
    private int ayahEnd;
    @Column(length = 300)
    private String title;
    /** Either externalUrl or objectKey must be provided. Streamed via CDN when external, signed link when private. */
    @Column(length = 1000)
    private String externalUrl;
    @Column(length = 500)
    private String objectKey;
    @Column(nullable = false, length = 20)
    private String format;
    private Long durationMs;
    @Column(length = 64)
    private String checksumSha256;
    @Column(nullable = false, length = 200)
    private String licenseName;
    @Column(length = 1000)
    private String licenseUrl;
    @Column(nullable = false, length = 2000)
    private String attribution;
    private UUID attributionId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AudioVerificationStatus verificationStatus = AudioVerificationStatus.PENDING;
    @Column(length = 1000)
    private String verificationNotes;
    private UUID verifiedBy;
    private Instant verifiedAt;
    @Column(nullable = false)
    private UUID createdBy;
}
