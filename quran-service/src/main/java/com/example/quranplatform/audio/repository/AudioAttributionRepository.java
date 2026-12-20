package com.example.quranplatform.audio.repository;

import com.example.quranplatform.audio.entity.AudioSourceAttribution;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AudioAttributionRepository extends JpaRepository<AudioSourceAttribution, UUID> {
    Optional<AudioSourceAttribution> findFirstBySourceNameAndAttributionTextAndVerifiedAtIsNotNull(
            String sourceName, String attributionText);
}
