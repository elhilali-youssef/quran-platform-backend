package com.example.quranplatform.quran.repository;

import com.example.quranplatform.quran.entity.DatasetStatus;
import com.example.quranplatform.quran.entity.QuranDatasetVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuranDatasetVersionRepository extends JpaRepository<QuranDatasetVersion, UUID> {
    List<QuranDatasetVersion> findByEditionIdOrderByImportedAtDesc(UUID editionId);
    Optional<QuranDatasetVersion> findFirstByEditionIdAndStatusOrderByPublishedAtDesc(UUID editionId, DatasetStatus status);
    List<QuranDatasetVersion> findTop10ByOrderByImportedAtDesc();
}
