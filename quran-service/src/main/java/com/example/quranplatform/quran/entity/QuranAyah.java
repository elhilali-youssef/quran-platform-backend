package com.example.quranplatform.quran.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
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
@Table(name = "quran_ayahs", uniqueConstraints = {
        @UniqueConstraint(name = "uq_quran_ayah", columnNames = {"edition_id", "surah_number", "ayah_number"})
}, indexes = {
        @Index(name = "idx_quran_ayah_edition_surah", columnList = "edition_id, surah_number, ayah_number"),
        @Index(name = "idx_quran_ayah_search", columnList = "edition_id, search_text")
})
@Getter @Setter @NoArgsConstructor
public class QuranAyah {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;
    @Column(nullable = false)
    private UUID editionId;
    @Column(nullable = false)
    private UUID datasetVersionId;
    @Column(nullable = false)
    private int surahNumber;
    @Column(nullable = false)
    private int ayahNumber;
    /** Exact canonical text from the imported source. Never normalized or edited by the application. */
    @Column(nullable = false, columnDefinition = "text")
    private String text;
    /** Derived search-only representation; canonical text above is never modified. */
    @Column(nullable = false, columnDefinition = "text")
    private String searchText;
    private Integer juz;
    private Integer pageStart;
    private Integer pageEnd;
    private Integer lineStart;
    private Integer lineEnd;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String sourceMetadataJson;
}
