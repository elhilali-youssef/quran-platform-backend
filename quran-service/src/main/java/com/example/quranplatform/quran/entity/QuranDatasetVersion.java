package com.example.quranplatform.quran.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "quran_dataset_versions")
@Getter @Setter @NoArgsConstructor
public class QuranDatasetVersion extends BaseEntity {
    @Column(nullable = false)
    private UUID editionId;
    @Column(nullable = false, length = 120)
    private String versionLabel;
    @Column(nullable = false, length = 200)
    private String sourceName;
    @Column(length = 100)
    private String sourceVersion;
    @Column(length = 1000)
    private String sourceUrl;
    @Column(nullable = false, length = 200)
    private String licenseName;
    @Column(length = 1000)
    private String licenseUrl;
    @Column(nullable = false, length = 2000)
    private String attribution;
    @Column(nullable = false, length = 64)
    private String checksumSha256;
    @Column(nullable = false, length = 60)
    private String sourceFormat;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DatasetStatus status = DatasetStatus.DRAFT;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String validationReportJson;
    @Column(nullable = false)
    private UUID importedBy;
    @Column(nullable = false)
    private Instant importedAt = Instant.now();
    private UUID publishedBy;
    private Instant publishedAt;
    @Column(nullable = false)
    private int totalAyahs;
    @Column(nullable = false)
    private int surahCount;
    @Column(nullable = false)
    private int pageCount;
    @Column(nullable = false)
    private boolean synthetic;
}
