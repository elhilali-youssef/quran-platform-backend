package com.example.quranplatform.audio.repository;

import com.example.quranplatform.audio.entity.AudioAsset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AudioAssetRepository extends JpaRepository<AudioAsset, UUID> {
    @Query("""
      select a from AudioAsset a
      where a.verificationStatus = com.example.quranplatform.audio.entity.AudioVerificationStatus.VERIFIED
        and (a.editionId = :editionId or (a.editionId is null and a.riwayahId = :riwayahId))
      order by a.surahNumber asc, a.ayahStart asc
      """)
    List<AudioAsset> findVerifiedForEdition(@Param("editionId") UUID editionId, @Param("riwayahId") UUID riwayahId);
}
