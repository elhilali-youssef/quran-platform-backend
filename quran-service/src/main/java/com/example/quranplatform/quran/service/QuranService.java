package com.example.quranplatform.quran.service;

import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.quran.dto.AyahDetailDto;
import com.example.quranplatform.quran.dto.AyahDto;
import com.example.quranplatform.quran.dto.AyahInfo;
import com.example.quranplatform.quran.dto.EditionDto;
import com.example.quranplatform.quran.dto.QuranPageDto;
import com.example.quranplatform.quran.dto.ReadingPositionDto;
import com.example.quranplatform.quran.dto.ReadingPositionRequest;
import com.example.quranplatform.quran.dto.SurahDto;
import com.example.quranplatform.quran.service.QuranReferenceLookup;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface QuranService extends QuranReferenceLookup {
    List<EditionDto> listEditions(CurrentUser actor);
    EditionDto getEdition(CurrentUser actor, UUID editionId);
    List<SurahDto> listSurahs(CurrentUser actor, UUID editionId);
    List<AyahDto> listSurahAyahs(CurrentUser actor, UUID editionId, int surahNumber);
    AyahDetailDto getAyah(CurrentUser actor, UUID ayahId);
    AyahDetailDto resolve(CurrentUser actor, UUID editionId, int surahNumber, int ayahNumber);
    QuranPageDto getPage(CurrentUser actor, UUID editionId, int pageNumber);
    PageResponse<AyahDto> search(CurrentUser actor, UUID editionId, String query, Pageable pageable);
    ReadingPositionDto getReadingPosition(CurrentUser actor, UUID editionId);
    ReadingPositionDto saveReadingPosition(CurrentUser actor, ReadingPositionRequest req);
    ResolvedAyah resolve(UUID editionId, int surahNumber, int ayahNumber);
    AyahInfo requireAyahById(UUID ayahId);
    AyahInfo requireAyah(UUID editionId, int surahNumber, int ayahNumber);
}
