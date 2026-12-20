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
@Table(name = "quran_reading_positions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_reading_position_user_edition", columnNames = {"user_id", "edition_id"})
})
@Getter @Setter @NoArgsConstructor
public class QuranReadingPosition extends BaseEntity {
    @Column(nullable = false)
    private UUID userId;
    @Column(nullable = false)
    private UUID editionId;
    @Column(nullable = false)
    private int surahNumber;
    @Column(nullable = false)
    private int ayahNumber;
    private Integer pageNumber;
}
