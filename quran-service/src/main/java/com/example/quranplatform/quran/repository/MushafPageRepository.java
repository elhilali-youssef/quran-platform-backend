package com.example.quranplatform.quran.repository;

import com.example.quranplatform.quran.entity.MushafPage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MushafPageRepository extends JpaRepository<MushafPage, UUID> {
    Optional<MushafPage> findByEditionIdAndPageNumber(UUID editionId, int pageNumber);
}
