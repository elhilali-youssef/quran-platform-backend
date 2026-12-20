package com.example.quranplatform.session.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "session_quran_references")
@Getter @Setter @NoArgsConstructor
public class SessionQuranReference extends BaseEntity {
    @Column(nullable = false)
    private UUID sessionId;
    @Column(nullable = false)
    private UUID ayahId;
    @Column(nullable = false)
    private UUID editionId;
    @Column(nullable = false)
    private int surahNumber;
    @Column(nullable = false)
    private int ayahNumber;
    @Column(length = 1000)
    private String note;
}
