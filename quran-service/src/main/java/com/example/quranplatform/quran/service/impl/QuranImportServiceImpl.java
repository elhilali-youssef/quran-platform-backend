package com.example.quranplatform.quran.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.quran.dto.DatasetDto;
import com.example.quranplatform.quran.dto.ImportCommand;
import com.example.quranplatform.quran.dto.ImportResult;
import com.example.quranplatform.quran.dto.ValidationReport;
import com.example.quranplatform.quran.entity.AyahPageRegion;
import com.example.quranplatform.quran.entity.DatasetStatus;
import com.example.quranplatform.quran.entity.MushafPage;
import com.example.quranplatform.quran.entity.QuranAyah;
import com.example.quranplatform.quran.entity.QuranDatasetVersion;
import com.example.quranplatform.quran.entity.QuranEdition;
import com.example.quranplatform.quran.entity.QuranEditionStatus;
import com.example.quranplatform.quran.entity.QuranRiwayah;
import com.example.quranplatform.quran.entity.QuranSurah;
import com.example.quranplatform.quran.provider.KfgqpcWarshJsonProvider;
import com.example.quranplatform.quran.provider.QuranDataProvider;
import com.example.quranplatform.quran.repository.AyahPageRegionRepository;
import com.example.quranplatform.quran.repository.MushafPageRepository;
import com.example.quranplatform.quran.repository.QuranAyahRepository;
import com.example.quranplatform.quran.repository.QuranDatasetVersionRepository;
import com.example.quranplatform.quran.repository.QuranEditionRepository;
import com.example.quranplatform.quran.repository.QuranRiwayahRepository;
import com.example.quranplatform.quran.repository.QuranSurahRepository;
import com.example.quranplatform.quran.service.ArabicSearchNormalizer;
import com.example.quranplatform.quran.service.QuranDatasetValidator;
import com.example.quranplatform.quran.service.QuranImportService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class QuranImportServiceImpl implements QuranImportService {
    private final QuranEditionRepository editionRepository;
    private final QuranRiwayahRepository riwayahRepository;
    private final QuranDatasetVersionRepository datasetRepository;
    private final QuranSurahRepository surahRepository;
    private final QuranAyahRepository ayahRepository;
    private final MushafPageRepository pageRepository;
    private final AyahPageRegionRepository regionRepository;
    private final List<QuranDataProvider> providers;
    private final QuranDatasetValidator validator;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;

    @Transactional
    public ImportResult importDataset(CurrentUser actor, byte[] bytes, ImportCommand cmd) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        if (bytes == null || bytes.length == 0) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Dataset file is required.");
        if (bytes.length > properties.getQuran().getMaxImportBytes()) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, ErrorCodes.VALIDATION_FAILED, "Dataset file exceeds maximum allowed size.");
        }
        String providerKey = cmd.providerKey() == null || cmd.providerKey().isBlank() ? KfgqpcWarshJsonProvider.KEY : cmd.providerKey().trim();
        QuranDataProvider provider = providers.stream().filter(p -> p.providerKey().equals(providerKey)).findFirst()
                .orElseThrow(() -> ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Unknown Quran dataset provider: " + providerKey));
        if ("synthetic-test".equals(providerKey) && !properties.getQuran().isAllowSyntheticProvider()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FEATURE_DISABLED, "The synthetic test provider is disabled.");
        }
        if (isBlank(cmd.editionCode()) || isBlank(cmd.editionName()) || isBlank(cmd.versionLabel())
                || isBlank(cmd.sourceName()) || isBlank(cmd.licenseName()) || isBlank(cmd.attribution())) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "editionCode, editionName, versionLabel, sourceName, licenseName and attribution are required.");
        }
        String riwayahCode = isBlank(cmd.riwayahCode()) ? "WARSH" : cmd.riwayahCode().trim().toUpperCase();
        QuranRiwayah riwayah = riwayahRepository.findByCodeIgnoreCase(riwayahCode)
                .orElseThrow(() -> ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Unknown riwayah code: " + riwayahCode));
        String editionCode = cmd.editionCode().trim();
        if (editionRepository.findByCodeIgnoreCase(editionCode).isPresent()) {
            throw ApiException.conflict(ErrorCodes.CONFLICT,
                    "Edition code already exists. Use a new edition code for a new dataset version so historical references remain stable.");
        }
        String checksum = sha256(bytes);
        QuranDataProvider.ImportMetadata metadata = new QuranDataProvider.ImportMetadata(editionCode, cmd.editionName().trim(),
                riwayahCode, cmd.versionLabel().trim(), cmd.sourceName().trim(), cmd.sourceVersion(), cmd.sourceUrl(),
                cmd.licenseName().trim(), cmd.licenseUrl(), cmd.attribution().trim(), cmd.declaredTotalAyahs());
        QuranDataProvider.DatasetPayload payload;
        try {
            payload = provider.parse(new ByteArrayInputStream(bytes), metadata);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dataset could not be parsed: " + e.getMessage());
        }
        ValidationReport report = validator.validate(metadata, payload, checksum, riwayahCode);

        QuranEdition edition = new QuranEdition();
        edition.setCode(editionCode);
        edition.setName(cmd.editionName().trim());
        edition.setRiwayahId(riwayah.getId());
        edition.setStatus(QuranEditionStatus.DRAFT);
        edition.setCreatedBy(actor.id());
        edition = editionRepository.save(edition);

        QuranDatasetVersion dataset = new QuranDatasetVersion();
        dataset.setEditionId(edition.getId());
        dataset.setVersionLabel(cmd.versionLabel().trim());
        dataset.setSourceName(cmd.sourceName().trim());
        dataset.setSourceVersion(cmd.sourceVersion());
        dataset.setSourceUrl(cmd.sourceUrl());
        dataset.setLicenseName(cmd.licenseName().trim());
        dataset.setLicenseUrl(cmd.licenseUrl());
        dataset.setAttribution(cmd.attribution().trim());
        dataset.setChecksumSha256(checksum);
        dataset.setSourceFormat(payload.sourceFormat() == null ? providerKey : payload.sourceFormat());
        dataset.setSynthetic(payload.synthetic());
        dataset.setImportedBy(actor.id());
        dataset.setImportedAt(Instant.now());
        dataset.setTotalAyahs(payload.ayahs() == null ? 0 : payload.ayahs().size());
        dataset.setSurahCount(payload.surahs() == null ? 0 : payload.surahs().size());
        dataset.setPageCount(payload.pages() == null ? 0 : payload.pages().size());
        dataset.setStatus(report.passed() ? DatasetStatus.VALIDATED : DatasetStatus.FAILED);
        dataset.setValidationReportJson(toJson(report));
        DatasetDto dto = toDto(datasetRepository.save(dataset), edition);

        if (report.passed()) {
            persistDataset(edition, dataset.getId(), payload);
            auditService.record(actor.id(), actor.keycloakSubject(), "QURAN_DATASET_IMPORTED", "QURAN_DATASET", dataset.getId().toString(),
                    null, Map.of("editionId", edition.getId().toString(), "editionCode", editionCode, "checksum", checksum,
                            "synthetic", payload.synthetic(), "ayahs", dataset.getTotalAyahs()), "Dataset imported and validated");
        } else {
            auditService.record(actor.id(), actor.keycloakSubject(), "QURAN_DATASET_VALIDATION_FAILED", "QURAN_DATASET", dataset.getId().toString(),
                    null, report, "Dataset validation failed");
        }
        return new ImportResult(dto, report.passed());
    }

    private void persistDataset(QuranEdition edition, UUID datasetVersionId, QuranDataProvider.DatasetPayload payload) {
        for (var s : payload.surahs()) {
            QuranSurah surah = new QuranSurah();
            surah.setEditionId(edition.getId());
            surah.setSurahNumber(s.number());
            surah.setNameAr(s.nameAr() == null ? "" : s.nameAr());
            surah.setNameEn(s.nameEn());
            surah.setAyahCount(s.ayahCount());
            surahRepository.save(surah);
        }
        Map<Integer, UUID> pageIds = new HashMap<>();
        for (var p : payload.pages()) {
            MushafPage page = new MushafPage();
            page.setEditionId(edition.getId());
            page.setPageNumber(p.pageNumber());
            page.setImageObjectKey(p.imageObjectKey());
            page.setWidth(p.width());
            page.setHeight(p.height());
            page.setCoordinateSpace(p.coordinateSpace() == null ? "NORMALIZED_LINES_15" : p.coordinateSpace());
            page = pageRepository.save(page);
            pageIds.put(p.pageNumber(), page.getId());
        }
        Map<String, UUID> ayahIds = new HashMap<>();
        List<QuranAyah> ayahs = new ArrayList<>();
        for (var a : payload.ayahs()) {
            QuranAyah ayah = new QuranAyah();
            UUID id = UUID.nameUUIDFromBytes(("quran-ayah:" + edition.getCode() + ":" + a.surahNumber() + ":" + a.ayahNumber()).getBytes(StandardCharsets.UTF_8));
            ayah.setId(id);
            ayah.setEditionId(edition.getId());
            ayah.setDatasetVersionId(datasetVersionId);
            ayah.setSurahNumber(a.surahNumber());
            ayah.setAyahNumber(a.ayahNumber());
            ayah.setText(a.text());
            ayah.setSearchText(ArabicSearchNormalizer.normalizeForSearch(a.text()));
            ayah.setJuz(a.juz());
            ayah.setPageStart(a.pageStart());
            ayah.setPageEnd(a.pageEnd());
            ayah.setLineStart(a.lineStart());
            ayah.setLineEnd(a.lineEnd());
            ayah.setSourceMetadataJson(a.metadata() == null ? null : toJson(a.metadata()));
            ayahIds.put(a.surahNumber() + ":" + a.ayahNumber(), id);
            ayahs.add(ayah);
        }
        ayahRepository.saveAll(ayahs);
        List<AyahPageRegion> regions = new ArrayList<>();
        for (var r : payload.regions()) {
            UUID ayahId = ayahIds.get(r.surahNumber() + ":" + r.ayahNumber());
            UUID pageId = pageIds.get(r.pageNumber());
            if (ayahId == null || pageId == null) continue;
            AyahPageRegion region = new AyahPageRegion();
            region.setAyahId(ayahId);
            region.setPageId(pageId);
            region.setRegionIndex(r.regionIndex());
            region.setX(r.x());
            region.setY(r.y());
            region.setWidth(r.width());
            region.setHeight(r.height());
            region.setNormalized(r.normalized());
            region.setLineIndex(r.lineIndex());
            regions.add(region);
        }
        regionRepository.saveAll(regions);
    }

    @Transactional
    public DatasetDto publish(CurrentUser actor, UUID datasetId) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        QuranDatasetVersion dataset = datasetRepository.findById(datasetId).orElseThrow(() -> ApiException.notFound("Quran dataset version"));
        QuranEdition edition = editionRepository.findById(dataset.getEditionId()).orElseThrow(() -> ApiException.notFound("Quran edition"));
        if (dataset.getStatus() != DatasetStatus.VALIDATED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only validated dataset versions can be published.");
        }
        for (QuranEdition other : editionRepository.findByRiwayahIdAndStatus(edition.getRiwayahId(), QuranEditionStatus.PUBLISHED)) {
            if (!other.getId().equals(edition.getId())) {
                other.setStatus(QuranEditionStatus.ARCHIVED);
                editionRepository.save(other);
            }
        }
        dataset.setStatus(DatasetStatus.PUBLISHED);
        dataset.setPublishedBy(actor.id());
        dataset.setPublishedAt(Instant.now());
        dataset = datasetRepository.save(dataset);
        edition.setStatus(QuranEditionStatus.PUBLISHED);
        edition = editionRepository.save(edition);
        auditService.record(actor.id(), actor.keycloakSubject(), "QURAN_DATASET_PUBLISHED", "QURAN_DATASET", dataset.getId().toString(),
                null, Map.of("editionId", edition.getId().toString(), "editionCode", edition.getCode(), "version", dataset.getVersionLabel(),
                        "checksum", dataset.getChecksumSha256()), "Dataset published");
        return toDto(dataset, edition);
    }

    @Transactional(readOnly = true)
    public List<DatasetDto> listDatasets(CurrentUser actor) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        Map<UUID, QuranEdition> editions = editionRepository.findAll().stream()
                .collect(java.util.stream.Collectors.toMap(QuranEdition::getId, e -> e));
        return datasetRepository.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "importedAt")).stream()
                .map(d -> toDto(d, editions.get(d.getEditionId()))).toList();
    }

    @Transactional(readOnly = true)
    public DatasetDto getDataset(CurrentUser actor, UUID datasetId) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        QuranDatasetVersion d = datasetRepository.findById(datasetId).orElseThrow(() -> ApiException.notFound("Quran dataset version"));
        QuranEdition e = editionRepository.findById(d.getEditionId()).orElseThrow(() -> ApiException.notFound("Quran edition"));
        return toDto(d, e);
    }

    private DatasetDto toDto(QuranDatasetVersion d, QuranEdition e) {
        ValidationReport report = null;
        if (d.getValidationReportJson() != null) {
            try { report = objectMapper.readValue(d.getValidationReportJson(), ValidationReport.class); }
            catch (Exception ignored) {}
        }
        return new DatasetDto(d.getId(), d.getEditionId(), e == null ? null : e.getCode(), e == null ? null : e.getName(),
                e == null ? null : e.getStatus().name(), d.getVersionLabel(), d.getStatus().name(), d.getSourceName(), d.getSourceVersion(),
                d.getSourceUrl(), d.getLicenseName(), d.getLicenseUrl(), d.getAttribution(), d.getChecksumSha256(), d.getSourceFormat(),
                d.isSynthetic(), d.getTotalAyahs(), d.getSurahCount(), d.getPageCount(), d.getImportedBy(), d.getImportedAt(),
                d.getPublishedBy(), d.getPublishedAt(), report);
    }

    private String sha256(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (Exception e) { throw new IllegalStateException("SHA-256 unavailable", e); }
    }

    private boolean isBlank(String s) { return s == null || s.isBlank(); }

    private String toJson(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("Unable to serialize JSON", e); }
    }
}
