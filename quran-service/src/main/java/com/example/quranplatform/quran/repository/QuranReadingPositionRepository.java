package com.example.quranplatform.quran.repository;

import com.example.quranplatform.quran.entity.QuranReadingPosition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface QuranReadingPositionRepository extends JpaRepository<QuranReadingPosition, UUID> {
    Optional<QuranReadingPosition> findByUserIdAndEditionId(UUID userId, UUID editionId);
    Optional<QuranReadingPosition> findFirstByUserIdOrderByUpdatedAtDesc(UUID userId);
}
