package com.example.quranplatform.quran.service.impl;

import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.storage.ObjectStorage;
import com.example.quranplatform.quran.dto.AyahDetailDto;
import com.example.quranplatform.quran.dto.AyahDto;
import com.example.quranplatform.quran.dto.AyahInfo;
import com.example.quranplatform.quran.dto.EditionDto;
import com.example.quranplatform.quran.dto.PageAyahDto;
import com.example.quranplatform.quran.dto.QuranPageDto;
import com.example.quranplatform.quran.dto.ReadingPositionDto;
import com.example.quranplatform.quran.dto.ReadingPositionRequest;
import com.example.quranplatform.quran.dto.RegionDto;
import com.example.quranplatform.quran.dto.SurahDto;
import com.example.quranplatform.quran.entity.AyahPageRegion;
import com.example.quranplatform.quran.entity.DatasetStatus;
import com.example.quranplatform.quran.entity.MushafPage;
import com.example.quranplatform.quran.entity.QuranAyah;
import com.example.quranplatform.quran.entity.QuranEdition;
import com.example.quranplatform.quran.entity.QuranEditionStatus;
import com.example.quranplatform.quran.entity.QuranReadingPosition;
import com.example.quranplatform.quran.entity.QuranRiwayah;
import com.example.quranplatform.quran.repository.AyahPageRegionRepository;
import com.example.quranplatform.quran.repository.MushafPageRepository;
import com.example.quranplatform.quran.repository.QuranAyahRepository;
import com.example.quranplatform.quran.repository.QuranDatasetVersionRepository;
import com.example.quranplatform.quran.repository.QuranEditionRepository;
import com.example.quranplatform.quran.repository.QuranReadingPositionRepository;
import com.example.quranplatform.quran.repository.QuranRiwayahRepository;
import com.example.quranplatform.quran.repository.QuranSurahRepository;
import com.example.quranplatform.quran.service.ArabicSearchNormalizer;
import com.example.quranplatform.quran.service.QuranService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuranServiceImpl implements QuranService {
    private final QuranEditionRepository editionRepository;
    private final QuranRiwayahRepository riwayahRepository;
    private final QuranDatasetVersionRepository datasetRepository;
    private final QuranSurahRepository surahRepository;
    private final QuranAyahRepository ayahRepository;
    private final MushafPageRepository pageRepository;
    private final AyahPageRegionRepository regionRepository;
    private final QuranReadingPositionRepository readingPositionRepository;
    private final ObjectStorage objectStorage;
    private final AppProperties properties;

    private EditionDto toEditionDto(QuranEdition e) {
        QuranRiwayah r = riwayahRepository.findById(e.getRiwayahId()).orElse(null);
        var published = datasetRepository.findFirstByEditionIdAndStatusOrderByPublishedAtDesc(e.getId(), DatasetStatus.PUBLISHED);
        var dataset = published.orElseGet(() -> datasetRepository.findByEditionIdOrderByImportedAtDesc(e.getId()).stream().findFirst().orElse(null));
        return new EditionDto(e.getId(), e.getCode(), e.getName(), r == null ? null : r.getCode(),
                r == null ? null : r.getNameAr(), r == null ? null : r.getNameEn(), e.getStatus().name(),
                dataset == null ? null : dataset.getVersionLabel(), dataset == null ? null : dataset.getSourceName(),
                dataset == null ? null : dataset.getSourceVersion(), dataset == null ? null : dataset.getSourceUrl(),
                dataset == null ? null : dataset.getLicenseName(), dataset == null ? null : dataset.getLicenseUrl(),
                dataset == null ? null : dataset.getAttribution(), dataset == null ? null : dataset.getChecksumSha256(),
                dataset == null ? null : dataset.getSourceFormat(), dataset == null ? null : dataset.getImportedAt(),
                dataset == null ? null : dataset.getPublishedAt(), dataset == null ? 0 : dataset.getTotalAyahs(),
                dataset == null ? 0 : dataset.getSurahCount(), dataset == null ? 0 : dataset.getPageCount(),
                dataset != null && dataset.isSynthetic());
    }

    @Transactional(readOnly = true)
    public List<EditionDto> listEditions(CurrentUser actor) {
        List<QuranEdition> editions = actor.platformAdmin()
                ? editionRepository.findAllByOrderByCreatedAtDesc()
                : editionRepository.findByStatusOrderByCreatedAtDesc(QuranEditionStatus.PUBLISHED);
        return editions.stream().map(this::toEditionDto).toList();
    }

    @Transactional(readOnly = true)
    public EditionDto getEdition(CurrentUser actor, UUID editionId) {
        return toEditionDto(requireReadableEdition(actor, editionId));
    }

    @Transactional(readOnly = true)
    private QuranEdition requireReadableEdition(CurrentUser actor, UUID editionId) {
        QuranEdition edition = editionRepository.findById(editionId).orElseThrow(() -> ApiException.notFound("Quran edition"));
        if (edition.getStatus() == QuranEditionStatus.DRAFT && !actor.platformAdmin()) {
            throw ApiException.notFound("Quran edition");
        }
        return edition;
    }

    @Transactional(readOnly = true)
    public List<SurahDto> listSurahs(CurrentUser actor, UUID editionId) {
        requireReadableEdition(actor, editionId);
        return surahRepository.findByEditionIdOrderBySurahNumberAsc(editionId).stream()
                .map(s -> new SurahDto(s.getId(), s.getEditionId(), s.getSurahNumber(), s.getNameAr(), s.getNameEn(), s.getAyahCount()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AyahDto> listSurahAyahs(CurrentUser actor, UUID editionId, int surahNumber) {
        requireReadableEdition(actor, editionId);
        var surahs = surahRepository.findByEditionIdAndSurahNumber(editionId, surahNumber);
        if (surahs.isEmpty()) throw ApiException.notFound("Surah");
        return ayahRepository.findByEditionIdAndSurahNumberOrderByAyahNumberAsc(editionId, surahNumber).stream().map(this::toAyahDto).toList();
    }

    @Transactional(readOnly = true)
    public AyahDetailDto getAyah(CurrentUser actor, UUID ayahId) {
        QuranAyah ayah = ayahRepository.findById(ayahId).orElseThrow(() -> ApiException.notFound("Ayah"));
        QuranEdition edition = editionRepository.findById(ayah.getEditionId()).orElseThrow(() -> ApiException.notFound("Quran edition"));
        if (edition.getStatus() == QuranEditionStatus.DRAFT && !actor.platformAdmin()) throw ApiException.notFound("Ayah");
        List<AyahPageRegion> regions = regionRepository.findByAyahIdOrderByRegionIndexAsc(ayahId);
        Map<UUID, MushafPage> pages = pageRepository.findAllById(regions.stream().map(AyahPageRegion::getPageId).distinct().toList())
                .stream().collect(Collectors.toMap(MushafPage::getId, Function.identity()));
        List<RegionDto> dtos = regions.stream().map(r -> {
            MushafPage p = pages.get(r.getPageId());
            return new RegionDto(p == null ? 0 : p.getPageNumber(), r.getRegionIndex(), r.getX(), r.getY(), r.getWidth(), r.getHeight(), r.isNormalized(), r.getLineIndex());
        }).toList();
        return new AyahDetailDto(toAyahDto(ayah), dtos);
    }

    @Transactional(readOnly = true)
    public AyahDetailDto resolve(CurrentUser actor, UUID editionId, int surahNumber, int ayahNumber) {
        requireReadableEdition(actor, editionId);
        QuranAyah ayah = ayahRepository.findByEditionIdAndSurahNumberAndAyahNumber(editionId, surahNumber, ayahNumber)
                .orElseThrow(() -> ApiException.notFound("Ayah"));
        return getAyah(actor, ayah.getId());
    }

    @Transactional(readOnly = true)
    public QuranPageDto getPage(CurrentUser actor, UUID editionId, int pageNumber) {
        QuranEdition edition = requireReadableEdition(actor, editionId);
        MushafPage page = pageRepository.findByEditionIdAndPageNumber(editionId, pageNumber).orElseThrow(() -> ApiException.notFound("Mushaf page"));
        List<QuranAyah> ayahs = ayahRepository
                .findByEditionIdAndPageStartLessThanEqualAndPageEndGreaterThanEqualOrderBySurahNumberAscAyahNumberAsc(editionId, pageNumber, pageNumber);
        List<AyahPageRegion> pageRegions = regionRepository.findByPageIdOrderByRegionIndexAsc(page.getId());
        Map<UUID, List<RegionDto>> regionsByAyah = new HashMap<>();
        for (AyahPageRegion r : pageRegions) {
            regionsByAyah.computeIfAbsent(r.getAyahId(), k -> new ArrayList<>())
                    .add(new RegionDto(pageNumber, r.getRegionIndex(), r.getX(), r.getY(), r.getWidth(), r.getHeight(), r.isNormalized(), r.getLineIndex()));
        }
        List<PageAyahDto> pageAyahs = ayahs.stream().map(a -> new PageAyahDto(a.getId(), a.getSurahNumber(), a.getAyahNumber(),
                a.getText(), regionsByAyah.getOrDefault(a.getId(), List.of()))).toList();
        String imageUrl = page.getImageObjectKey() == null
                ? freePageArtworkUrl(edition, pageNumber)
                : objectStorage.createDownloadUrl(page.getImageObjectKey(), "page-" + pageNumber, 300);
        return new QuranPageDto(editionId, pageNumber, page.getWidth(), page.getHeight(), page.getCoordinateSpace(), imageUrl, page.getChecksumSha256(), pageAyahs);
    }

    /** Free KFGQPC Warsh Mushaf page SVGs published by quran.ws (CC BY 4.0 data, KFGQPC terms for artwork). */
    private String freePageArtworkUrl(QuranEdition edition, int pageNumber) {
        AppProperties.Quran.FreeWarsh cfg = properties.getQuran().getFreeWarsh();
        String base = cfg.getPageArtworkBaseUrl();
        if (base == null || base.isBlank() || !cfg.getEditionCode().equalsIgnoreCase(edition.getCode())) return null;
        if (!base.endsWith("/")) base = base + "/";
        return base + String.format("%03d.svg", pageNumber);
    }

    @Transactional(readOnly = true)
    public PageResponse<AyahDto> search(CurrentUser actor, UUID editionId, String query, Pageable pageable) {
        requireReadableEdition(actor, editionId);
        String normalized = ArabicSearchNormalizer.normalizeForSearch(query);
        if (normalized.isBlank()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Search query must not be blank.");
        Page<QuranAyah> page = ayahRepository.search(editionId, normalized, pageable);
        return PageResponse.of(page, page.getContent().stream().map(this::toAyahDto).toList());
    }

    @Transactional(readOnly = true)
    public ReadingPositionDto getReadingPosition(CurrentUser actor, UUID editionId) {
        requireReadableEdition(actor, editionId);
        return readingPositionRepository.findByUserIdAndEditionId(actor.id(), editionId)
                .map(p -> new ReadingPositionDto(p.getEditionId(), p.getSurahNumber(), p.getAyahNumber(), p.getPageNumber(), p.getUpdatedAt()))
                .orElse(null);
    }

    @Transactional
    public ReadingPositionDto saveReadingPosition(CurrentUser actor, ReadingPositionRequest req) {
        requireReadableEdition(actor, req.editionId());
        QuranAyah ayah = ayahRepository.findByEditionIdAndSurahNumberAndAyahNumber(req.editionId(), req.surahNumber(), req.ayahNumber())
                .orElseThrow(() -> ApiException.notFound("Ayah"));
        QuranReadingPosition pos = readingPositionRepository.findByUserIdAndEditionId(actor.id(), req.editionId()).orElseGet(() -> {
            QuranReadingPosition p = new QuranReadingPosition();
            p.setUserId(actor.id());
            p.setEditionId(req.editionId());
            return p;
        });
        pos.setSurahNumber(req.surahNumber());
        pos.setAyahNumber(req.ayahNumber());
        pos.setPageNumber(req.pageNumber() != null ? req.pageNumber() : ayah.getPageStart());
        QuranReadingPosition saved = readingPositionRepository.save(pos);
        return new ReadingPositionDto(saved.getEditionId(), saved.getSurahNumber(), saved.getAyahNumber(), saved.getPageNumber(), saved.getUpdatedAt());
    }

    @Override
    @Transactional(readOnly = true)
    public ResolvedAyah resolve(UUID editionId, int surahNumber, int ayahNumber) {
        QuranAyah ayah = ayahRepository.findByEditionIdAndSurahNumberAndAyahNumber(editionId, surahNumber, ayahNumber)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED,
                        "Quran reference does not resolve in the selected edition: surah " + surahNumber + ", ayah " + ayahNumber + "."));
        return new ResolvedAyah(ayah.getId(), ayah.getEditionId(), ayah.getSurahNumber(), ayah.getAyahNumber());
    }

    @Transactional(readOnly = true)
    public AyahInfo requireAyahById(UUID ayahId) {
        QuranAyah a = ayahRepository.findById(ayahId).orElseThrow(() -> ApiException.notFound("Ayah"));
        return toAyahInfo(a);
    }

    @Transactional(readOnly = true)
    public AyahInfo requireAyah(UUID editionId, int surahNumber, int ayahNumber) {
        QuranAyah a = ayahRepository.findByEditionIdAndSurahNumberAndAyahNumber(editionId, surahNumber, ayahNumber)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED,
                        "Quran reference does not resolve in the selected edition."));
        return toAyahInfo(a);
    }

    private AyahInfo toAyahInfo(QuranAyah a) {
        return new AyahInfo(a.getId(), a.getEditionId(), a.getSurahNumber(), a.getAyahNumber(), a.getText(), a.getPageStart(), a.getPageEnd(), a.getJuz());
    }

    private AyahDto toAyahDto(QuranAyah a) {
        return new AyahDto(a.getId(), a.getEditionId(), a.getSurahNumber(), a.getAyahNumber(), a.getText(), a.getJuz(),
                a.getPageStart(), a.getPageEnd(), a.getLineStart(), a.getLineEnd());
    }
}
