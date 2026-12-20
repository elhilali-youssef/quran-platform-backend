package com.example.quranplatform.quran.repository;

import com.example.quranplatform.quran.entity.QuranSurah;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuranSurahRepository extends JpaRepository<QuranSurah, UUID> {
    List<QuranSurah> findByEditionIdOrderBySurahNumberAsc(UUID editionId);
    Optional<QuranSurah> findByEditionIdAndSurahNumber(UUID editionId, int surahNumber);
}
