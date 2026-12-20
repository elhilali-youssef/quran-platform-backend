package com.example.quranplatform.quran.repository;

import com.example.quranplatform.quran.entity.QuranAyah;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuranAyahRepository extends JpaRepository<QuranAyah, UUID> {
    Optional<QuranAyah> findByEditionIdAndSurahNumberAndAyahNumber(UUID editionId, int surahNumber, int ayahNumber);
    List<QuranAyah> findByEditionIdAndSurahNumberOrderByAyahNumberAsc(UUID editionId, int surahNumber);
    List<QuranAyah> findByEditionIdAndPageStartLessThanEqualAndPageEndGreaterThanEqualOrderBySurahNumberAscAyahNumberAsc(UUID editionId, int pageEnd, int pageStart);
    long countByEditionId(UUID editionId);

    @Query("""
      select a from QuranAyah a
      where a.editionId = :editionId and lower(a.searchText) like lower(concat('%', cast(:q as string), '%'))
      order by a.surahNumber asc, a.ayahNumber asc
      """)
    Page<QuranAyah> search(@Param("editionId") UUID editionId, @Param("q") String normalizedQuery, Pageable pageable);
}
