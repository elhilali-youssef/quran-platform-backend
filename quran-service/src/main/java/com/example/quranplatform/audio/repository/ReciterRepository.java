package com.example.quranplatform.audio.repository;

import com.example.quranplatform.audio.entity.Reciter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReciterRepository extends JpaRepository<Reciter, UUID> {
    Optional<Reciter> findByCodeIgnoreCase(String code);
    List<Reciter> findByActiveTrueOrderByNameArAsc();
    List<Reciter> findAllByOrderByNameArAsc();
}
