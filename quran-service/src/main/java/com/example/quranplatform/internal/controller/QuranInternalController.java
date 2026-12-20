package com.example.quranplatform.internal.controller;

import io.swagger.v3.oas.annotations.Hidden;
import com.example.quranplatform.quran.client.QuranDtos;
import com.example.quranplatform.quran.dto.AyahInfo;
import com.example.quranplatform.quran.dto.SurahDto;
import com.example.quranplatform.quran.entity.QuranDatasetVersion;
import com.example.quranplatform.quran.entity.QuranEdition;
import com.example.quranplatform.quran.entity.QuranEditionStatus;
import com.example.quranplatform.quran.entity.QuranReadingPosition;
import com.example.quranplatform.quran.repository.QuranDatasetVersionRepository;
import com.example.quranplatform.quran.repository.QuranEditionRepository;
import com.example.quranplatform.quran.repository.QuranReadingPositionRepository;
import com.example.quranplatform.quran.repository.QuranSurahRepository;
import com.example.quranplatform.quran.service.QuranService;
import com.example.quranplatform.quran.service.QuranReferenceLookup;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Hidden
@RestController
@RequestMapping("/internal/v1/quran")
@RequiredArgsConstructor
public class QuranInternalController {
    private final QuranService quranService;
    private final QuranEditionRepository editionRepository;
    private final QuranDatasetVersionRepository datasetRepository;
    private final QuranReadingPositionRepository readingPositionRepository;
    private final QuranSurahRepository surahRepository;

    @GetMapping("/ayah-by-id/{ayahId}")
    public AyahInfo ayahById(@PathVariable UUID ayahId) { return quranService.requireAyahById(ayahId); }

    @GetMapping("/ayah")
    public AyahInfo ayah(@RequestParam UUID editionId, @RequestParam int surahNumber, @RequestParam int ayahNumber) {
        return quranService.requireAyah(editionId, surahNumber, ayahNumber);
    }

    @GetMapping("/resolve")
    public QuranReferenceLookup.ResolvedAyah resolve(@RequestParam UUID editionId, @RequestParam int surahNumber,
                                                     @RequestParam int ayahNumber) {
        return quranService.resolve(editionId, surahNumber, ayahNumber);
    }

    @GetMapping("/editions/{editionId}/surahs")
    public List<SurahDto> surahs(@PathVariable UUID editionId) {
        return surahRepository.findByEditionIdOrderBySurahNumberAsc(editionId).stream()
                .map(s -> new SurahDto(s.getId(), s.getEditionId(), s.getSurahNumber(), s.getNameAr(), s.getNameEn(), s.getAyahCount()))
                .toList();
    }

    @GetMapping("/editions/stats")
    public QuranDtos.EditionStats editionStats() {
        List<QuranEdition> editions = editionRepository.findAllByOrderByCreatedAtDesc();
        long published = editions.stream().filter(e -> e.getStatus() == QuranEditionStatus.PUBLISHED).count();
        List<QuranDtos.DatasetSummary> datasets = datasetRepository.findTop10ByOrderByImportedAtDesc().stream()
                .map(d -> new QuranDtos.DatasetSummary(d.getId(), d.getEditionId(), d.getVersionLabel(), d.getStatus().name(),
                        d.isSynthetic(), d.getTotalAyahs(), d.getImportedAt(), d.getPublishedAt()))
                .toList();
        return new QuranDtos.EditionStats(editions.size(), published, datasets);
    }

    @GetMapping("/reading-positions/latest")
    public QuranDtos.ReadingPositionSummary latest(@RequestParam UUID userId) {
        QuranReadingPosition r = readingPositionRepository.findFirstByUserIdOrderByUpdatedAtDesc(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new QuranDtos.ReadingPositionSummary(r.getEditionId(), r.getSurahNumber(), r.getAyahNumber(),
                r.getPageNumber(), r.getUpdatedAt());
    }
}
