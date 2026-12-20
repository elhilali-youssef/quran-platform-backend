package com.example.quranplatform.quran.repository;

import com.example.quranplatform.quran.entity.QuranEdition;
import com.example.quranplatform.quran.entity.QuranEditionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuranEditionRepository extends JpaRepository<QuranEdition, UUID> {
    Optional<QuranEdition> findByCodeIgnoreCase(String code);
    List<QuranEdition> findByStatusOrderByCreatedAtDesc(QuranEditionStatus status);
    List<QuranEdition> findByRiwayahIdAndStatus(UUID riwayahId, QuranEditionStatus status);
    List<QuranEdition> findAllByOrderByCreatedAtDesc();
}
