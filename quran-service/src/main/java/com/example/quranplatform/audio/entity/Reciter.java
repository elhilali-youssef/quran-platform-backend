package com.example.quranplatform.audio.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "reciters")
@Getter @Setter @NoArgsConstructor
public class Reciter extends BaseEntity {
    @Column(nullable = false, unique = true, length = 80)
    private String code;
    @Column(nullable = false, length = 200)
    private String nameAr;
    @Column(nullable = false, length = 200)
    private String nameEn;
    @Column(length = 2000)
    private String description;
    @Column(nullable = false)
    private boolean active = true;
}
