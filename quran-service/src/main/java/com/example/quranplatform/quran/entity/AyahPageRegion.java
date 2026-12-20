package com.example.quranplatform.quran.entity;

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
@Table(name = "ayah_page_regions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_ayah_page_region", columnNames = {"ayah_id", "page_id", "region_index"})
}, indexes = {
        @Index(name = "idx_ayah_region_page", columnList = "page_id"),
        @Index(name = "idx_ayah_region_ayah", columnList = "ayah_id")
})
@Getter @Setter @NoArgsConstructor
public class AyahPageRegion extends BaseEntity {
    @Column(nullable = false)
    private UUID ayahId;
    @Column(nullable = false)
    private UUID pageId;
    @Column(nullable = false)
    private int regionIndex;
    @Column(nullable = false)
    private double x;
    @Column(nullable = false)
    private double y;
    @Column(nullable = false)
    private double width;
    @Column(nullable = false)
    private double height;
    @Column(nullable = false)
    private boolean normalized = true;
    private Integer lineIndex;
}
