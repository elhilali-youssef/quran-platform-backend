package com.example.quranplatform.audio.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "audio_segments", uniqueConstraints = {
        @UniqueConstraint(name = "uq_audio_segment_asset_ayah", columnNames = {"asset_id", "surah_number", "ayah_number"})
}, indexes = {
        @Index(name = "idx_audio_segments_lookup", columnList = "edition_id, reciter_id, surah_number, ayah_number"),
        @Index(name = "idx_audio_segments_riwayah", columnList = "riwayah_id, surah_number, ayah_number")
})
@Getter @Setter @NoArgsConstructor
public class AudioSegment extends BaseEntity {
    @Column(nullable = false)
    private UUID assetId;
    @Column(nullable = false)
    private UUID reciterId;
    private UUID editionId;
    @Column(nullable = false)
    private UUID riwayahId;
    @Column(nullable = false)
    private int surahNumber;
    @Column(nullable = false)
    private int ayahNumber;
    @Column(nullable = false)
    private long startOffsetMs;
    @Column(nullable = false)
    private long endOffsetMs;
    @Column(length = 1000)
    private String segmentUrl;
}
