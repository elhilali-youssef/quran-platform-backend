package com.example.quranplatform.audio.repository;

import com.example.quranplatform.audio.entity.AudioSegment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AudioSegmentRepository extends JpaRepository<AudioSegment, UUID> {
    List<AudioSegment> findByAssetIdOrderBySurahNumberAscAyahNumberAsc(UUID assetId);
    void deleteByAssetId(UUID assetId);

    @Query("""
      select s from AudioSegment s
      where s.assetId in :assetIds and s.surahNumber = :surahNumber and s.ayahNumber between :fromAyah and :toAyah
      order by s.ayahNumber asc, s.startOffsetMs asc
      """)
    List<AudioSegment> findInRange(@Param("assetIds") Collection<UUID> assetIds, @Param("surahNumber") int surahNumber,
                                   @Param("fromAyah") int fromAyah, @Param("toAyah") int toAyah);

    @Query("select s from AudioSegment s where s.editionId = :editionId and s.surahNumber = :surahNumber and s.ayahNumber = :ayahNumber")
    List<AudioSegment> findByEditionAndAyah(@Param("editionId") UUID editionId, @Param("surahNumber") int surahNumber, @Param("ayahNumber") int ayahNumber);
}
