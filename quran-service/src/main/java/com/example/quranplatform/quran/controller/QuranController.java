package com.example.quranplatform.quran.controller;

import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.quran.dto.AyahDetailDto;
import com.example.quranplatform.quran.dto.AyahDto;
import com.example.quranplatform.quran.dto.EditionDto;
import com.example.quranplatform.quran.dto.QuranPageDto;
import com.example.quranplatform.quran.dto.ReadingPositionDto;
import com.example.quranplatform.quran.dto.ReadingPositionRequest;
import com.example.quranplatform.quran.dto.SurahDto;
import com.example.quranplatform.quran.service.QuranService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Quran reader")
public class QuranController {
    private final QuranService service;
    private final CurrentUserService currentUserService;

    @GetMapping("/quran/editions")
    public List<EditionDto> editions() {
        return service.listEditions(currentUserService.requireCurrentUser());
    }

    @GetMapping("/quran/editions/{editionId}")
    public EditionDto edition(@PathVariable UUID editionId) {
        return service.getEdition(currentUserService.requireCurrentUser(), editionId);
    }

    @GetMapping("/quran/surahs")
    public List<SurahDto> surahs(@RequestParam UUID editionId) {
        return service.listSurahs(currentUserService.requireCurrentUser(), editionId);
    }

    @GetMapping("/quran/surahs/{surahNumber}/ayahs")
    public List<AyahDto> surahAyahs(@PathVariable int surahNumber, @RequestParam UUID editionId) {
        return service.listSurahAyahs(currentUserService.requireCurrentUser(), editionId, surahNumber);
    }

    @GetMapping("/quran/ayahs/{ayahId}")
    public AyahDetailDto ayah(@PathVariable UUID ayahId) {
        return service.getAyah(currentUserService.requireCurrentUser(), ayahId);
    }

    @GetMapping("/quran/pages/{pageNumber}")
    public QuranPageDto page(@PathVariable int pageNumber, @RequestParam UUID editionId) {
        return service.getPage(currentUserService.requireCurrentUser(), editionId, pageNumber);
    }

    @GetMapping("/quran/resolve")
    public AyahDetailDto resolve(@RequestParam UUID editionId, @RequestParam int surah, @RequestParam int ayah) {
        return service.resolve(currentUserService.requireCurrentUser(), editionId, surah, ayah);
    }

    @GetMapping("/quran/search")
    public PageResponse<AyahDto> search(@RequestParam UUID editionId, @RequestParam String q,
                                                     @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return service.search(currentUserService.requireCurrentUser(), editionId, q, pageable);
    }

    @GetMapping("/users/me/quran/reading-position")
    public ReadingPositionDto getReadingPosition(@RequestParam UUID editionId) {
        return service.getReadingPosition(currentUserService.requireCurrentUser(), editionId);
    }

    @PutMapping("/users/me/quran/reading-position")
    public ReadingPositionDto saveReadingPosition(@Valid @RequestBody ReadingPositionRequest request) {
        return service.saveReadingPosition(currentUserService.requireCurrentUser(), request);
    }
}
