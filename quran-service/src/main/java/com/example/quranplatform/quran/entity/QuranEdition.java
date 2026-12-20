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

import java.util.UUID;

@Entity
@Table(name = "quran_editions")
@Getter @Setter @NoArgsConstructor
public class QuranEdition extends BaseEntity {
    @Column(nullable = false, unique = true, length = 120)
    private String code;
    @Column(nullable = false, length = 250)
    private String name;
    @Column(nullable = false)
    private UUID riwayahId;
    @Column(length = 2000)
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuranEditionStatus status = QuranEditionStatus.DRAFT;
    private UUID createdBy;
}
