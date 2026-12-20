package com.example.quranplatform.quran.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "quran_riwayat")
@Getter @Setter @NoArgsConstructor
public class QuranRiwayah extends BaseEntity {
    @Column(nullable = false, unique = true, length = 40)
    private String code;
    @Column(nullable = false, length = 120)
    private String nameAr;
    @Column(nullable = false, length = 120)
    private String nameEn;
    @Column(length = 1000)
    private String description;
    @Column(nullable = false)
    private boolean active = true;
}
