package com.example.quranplatform.quran.repository;

import com.example.quranplatform.quran.entity.AyahPageRegion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AyahPageRegionRepository extends JpaRepository<AyahPageRegion, UUID> {
    List<AyahPageRegion> findByAyahIdOrderByRegionIndexAsc(UUID ayahId);
    List<AyahPageRegion> findByPageIdOrderByRegionIndexAsc(UUID pageId);
    List<AyahPageRegion> findByPageIdInOrderByRegionIndexAsc(Collection<UUID> pageIds);
    List<AyahPageRegion> findByAyahIdInOrderByRegionIndexAsc(Collection<UUID> ayahIds);
}
