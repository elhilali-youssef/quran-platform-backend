package com.example.quranplatform.recitation.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "tajweed_rules", indexes = {
        @Index(name = "idx_tajweed_rules_parent", columnList = "parent_id")
})
@Getter @Setter @NoArgsConstructor
public class TajweedRule extends BaseEntity {
    @Column(nullable = false, unique = true, length = 80)
    private String code;
    @Column(nullable = false, length = 200)
    private String nameAr;
    @Column(length = 200)
    private String nameEn;
    @Column(length = 200)
    private String nameFr;
    @Column(length = 2000)
    private String description;
    private UUID parentId;
    @Column(length = 80)
    private String category;
    @Column(nullable = false)
    private boolean active = true;
    @Column(nullable = false, length = 20)
    private String taxonomyVersion = "1.0";
    @Column(nullable = false)
    private int sortOrder = 100;
}
