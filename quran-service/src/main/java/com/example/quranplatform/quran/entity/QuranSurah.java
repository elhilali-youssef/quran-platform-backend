package com.example.quranplatform.quran.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "quran_surahs", uniqueConstraints = {
        @UniqueConstraint(name = "uq_quran_surah", columnNames = {"edition_id", "surah_number"})
})
@Getter @Setter @NoArgsConstructor
public class QuranSurah extends BaseEntity {
    @Column(nullable = false)
    private UUID editionId;
    @Column(nullable = false)
    private int surahNumber;
    @Column(nullable = false, length = 200)
    private String nameAr;
    @Column(length = 200)
    private String nameEn;
    @Column(nullable = false)
    private int ayahCount;
}
