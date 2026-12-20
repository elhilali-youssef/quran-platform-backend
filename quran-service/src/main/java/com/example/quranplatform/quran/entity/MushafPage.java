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
@Table(name = "mushaf_pages", uniqueConstraints = {
        @UniqueConstraint(name = "uq_mushaf_page", columnNames = {"edition_id", "page_number"})
})
@Getter @Setter @NoArgsConstructor
public class MushafPage extends BaseEntity {
    @Column(nullable = false)
    private UUID editionId;
    @Column(nullable = false)
    private int pageNumber;
    @Column(length = 500)
    private String imageObjectKey;
    private Integer width;
    private Integer height;
    @Column(nullable = false, length = 80)
    private String coordinateSpace = "NORMALIZED_LINES";
    @Column(length = 64)
    private String checksumSha256;
}
