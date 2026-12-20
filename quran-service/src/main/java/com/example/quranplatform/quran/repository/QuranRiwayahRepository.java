package com.example.quranplatform.quran.repository;

import com.example.quranplatform.quran.entity.QuranRiwayah;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface QuranRiwayahRepository extends JpaRepository<QuranRiwayah, UUID> {
    Optional<QuranRiwayah> findByCodeIgnoreCase(String code);
}
