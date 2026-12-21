package com.example.quranplatform.audio.service.impl;

import com.example.quranplatform.audio.dto.AssetDto;
import com.example.quranplatform.audio.dto.AttributionDto;
import com.example.quranplatform.audio.dto.AttributionRequest;
import com.example.quranplatform.audio.dto.CreateAssetRequest;
import com.example.quranplatform.audio.dto.PlaybackPlan;
import com.example.quranplatform.audio.dto.PlaybackSegment;
import com.example.quranplatform.audio.dto.ReciterDto;
import com.example.quranplatform.audio.dto.ReciterRequest;
import com.example.quranplatform.audio.dto.SegmentDto;
import com.example.quranplatform.audio.dto.SegmentRequest;
import com.example.quranplatform.audio.dto.VerifyRequest;
import com.example.quranplatform.audio.entity.AudioAsset;
import com.example.quranplatform.audio.entity.AudioSegment;
import com.example.quranplatform.audio.entity.AudioSourceAttribution;
import com.example.quranplatform.audio.entity.AudioVerificationStatus;
import com.example.quranplatform.audio.entity.Reciter;
import com.example.quranplatform.audio.mapper.AudioMapper;
import com.example.quranplatform.audio.repository.AudioAssetRepository;
import com.example.quranplatform.audio.repository.AudioAttributionRepository;
import com.example.quranplatform.audio.repository.AudioSegmentRepository;
import com.example.quranplatform.audio.repository.ReciterRepository;
import com.example.quranplatform.audio.service.AudioService;
import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.storage.ObjectStorage;
import com.example.quranplatform.quran.entity.QuranEdition;
import com.example.quranplatform.quran.entity.QuranEditionStatus;
import com.example.quranplatform.quran.entity.QuranRiwayah;
import com.example.quranplatform.quran.repository.QuranEditionRepository;
import com.example.quranplatform.quran.repository.QuranRiwayahRepository;
import com.example.quranplatform.quran.service.QuranService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AudioServiceImpl implements AudioService {
    private final ReciterRepository reciterRepository;
    private final AudioAssetRepository assetRepository;
    private final AudioSegmentRepository segmentRepository;
    private final AudioAttributionRepository attributionRepository;
    private final QuranEditionRepository editionRepository;
    private final QuranRiwayahRepository riwayahRepository;
    private final QuranService quranService;
    private final ObjectStorage objectStorage;
    private final AuditService auditService;
    private final AudioMapper audioMapper;

    // ---- Reciters ----
    @Transactional
    public ReciterDto createReciter(CurrentUser actor, ReciterRequest req) {
        requireAdmin(actor);
        String code = req.code().trim().toLowerCase();
        if (reciterRepository.findByCodeIgnoreCase(code).isPresent()) throw ApiException.conflict(ErrorCodes.CONFLICT, "A reciter with this code already exists.");
        Reciter r = new Reciter();
        r.setCode(code);
        r.setNameAr(req.nameAr().trim());
        r.setNameEn(req.nameEn().trim());
        r.setDescription(req.description());
        r.setActive(true);
        Reciter saved = reciterRepository.save(r);
        auditService.record(actor.id(), actor.keycloakSubject(), "RECITER_CREATED", "RECITER", saved.getId().toString(), null, audioMapper.toReciterDto(saved), null);
        return audioMapper.toReciterDto(saved);
    }

    @Transactional
    public ReciterDto setReciterActive(CurrentUser actor, UUID reciterId, boolean active) {
        requireAdmin(actor);
        Reciter r = reciterRepository.findById(reciterId).orElseThrow(() -> ApiException.notFound("Reciter"));
        r.setActive(active);
        return audioMapper.toReciterDto(reciterRepository.save(r));
    }

    @Transactional(readOnly = true)
    public List<ReciterDto> listReciters(CurrentUser actor, UUID editionId) {
        if (editionId == null) return reciterRepository.findByActiveTrueOrderByNameArAsc().stream().map(audioMapper::toReciterDto).toList();
        QuranEdition edition = editionRepository.findById(editionId).orElseThrow(() -> ApiException.notFound("Quran edition"));
        if (edition.getStatus() != com.example.quranplatform.quran.entity.QuranEditionStatus.PUBLISHED && !actor.platformAdmin()) {
            throw ApiException.notFound("Quran edition");
        }
        Set<UUID> compatible = new LinkedHashSet<>();
        for (AudioAsset a : assetRepository.findVerifiedForEdition(edition.getId(), edition.getRiwayahId())) compatible.add(a.getReciterId());
        return reciterRepository.findAllById(compatible).stream()
                .sorted(Comparator.comparing(Reciter::getNameAr))
                .map(audioMapper::toReciterDto).toList();
    }

    @Transactional(readOnly = true)
    public List<ReciterDto> listAllReciters(CurrentUser actor) {
        requireAdmin(actor);
        return reciterRepository.findAllByOrderByNameArAsc().stream().map(audioMapper::toReciterDto).toList();
    }

    // ---- Attributions ----
    @Transactional
    public AttributionDto createAttribution(CurrentUser actor, AttributionRequest req) {
        requireAdmin(actor);
        AudioSourceAttribution a = new AudioSourceAttribution();
        a.setSourceName(req.sourceName().trim());
        a.setSourceUrl(req.sourceUrl());
        a.setLicenseName(req.licenseName().trim());
        a.setLicenseUrl(req.licenseUrl());
        a.setAttributionText(req.attributionText().trim());
        a.setNotes(req.notes());
        a.setCreatedBy(actor.id());
        AudioSourceAttribution saved = attributionRepository.save(a);
        auditService.record(actor.id(), actor.keycloakSubject(), "AUDIO_ATTRIBUTION_CREATED", "AUDIO_ATTRIBUTION", saved.getId().toString(), null, audioMapper.toAttributionDto(saved), null);
        return audioMapper.toAttributionDto(saved);
    }

    @Transactional
    public AttributionDto verifyAttribution(CurrentUser actor, UUID attributionId) {
        requireAdmin(actor);
        AudioSourceAttribution a = attributionRepository.findById(attributionId).orElseThrow(() -> ApiException.notFound("Audio attribution"));
        a.setVerifiedBy(actor.id());
        a.setVerifiedAt(Instant.now());
        return audioMapper.toAttributionDto(attributionRepository.save(a));
    }

    @Transactional(readOnly = true)
    public List<AttributionDto> listAttributions(CurrentUser actor) {
        requireAdmin(actor);
        return attributionRepository.findAll().stream().map(audioMapper::toAttributionDto).toList();
    }

    // ---- Assets ----
    @Transactional
    public AssetDto createAsset(CurrentUser actor, CreateAssetRequest req) {
        requireAdmin(actor);
        Reciter reciter = reciterRepository.findById(req.reciterId()).orElseThrow(() -> ApiException.notFound("Reciter"));
        QuranRiwayah riwayah = riwayahRepository.findById(req.riwayahId()).orElseThrow(() -> ApiException.notFound("Riwayah"));
        QuranEdition edition = null;
        if (req.editionId() != null) {
            edition = editionRepository.findById(req.editionId()).orElseThrow(() -> ApiException.notFound("Quran edition"));
            if (!edition.getRiwayahId().equals(riwayah.getId())) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "The selected edition belongs to a different riwayah than the audio asset.");
            }
        }
        if (req.ayahEnd() < req.ayahStart()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "ayahEnd must not be before ayahStart.");
        boolean hasExternal = req.externalUrl() != null && !req.externalUrl().isBlank();
        boolean hasObject = req.objectKey() != null && !req.objectKey().isBlank();
        boolean allSegmentsHaveUrl = req.segments() != null && !req.segments().isEmpty()
                && req.segments().stream().allMatch(s -> s.segmentUrl() != null && !s.segmentUrl().isBlank());
        if (hasExternal && hasObject) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Provide only one of externalUrl or objectKey.");
        if (!hasExternal && !hasObject && !allSegmentsHaveUrl) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Provide externalUrl, objectKey, or a segmentUrl on every segment.");
        }
        if (hasExternal && !req.externalUrl().trim().toLowerCase().startsWith("https://")) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "externalUrl must use https.");
        }
        if (edition != null) {
            // Verify the declared range resolves in the edition; never infer ayah numbering.
            for (int ayah = req.ayahStart(); ayah <= req.ayahEnd(); ayah++) {
                quranService.requireAyah(edition.getId(), req.surahNumber(), ayah);
            }
        }
        if (req.attributionId() != null) {
            AudioSourceAttribution attr = attributionRepository.findById(req.attributionId()).orElseThrow(() -> ApiException.notFound("Audio attribution"));
            if (attr.getVerifiedAt() == null) {
                throw ApiException.badRequest(ErrorCodes.INVALID_STATE, "The selected audio attribution has not been verified.");
            }
        }
        validateSegments(req, edition != null);
        AudioAsset asset = new AudioAsset();
        asset.setReciterId(reciter.getId());
        asset.setEditionId(edition == null ? null : edition.getId());
        asset.setRiwayahId(riwayah.getId());
        asset.setSurahNumber(req.surahNumber());
        asset.setAyahStart(req.ayahStart());
        asset.setAyahEnd(req.ayahEnd());
        asset.setTitle(req.title());
        asset.setExternalUrl(hasExternal ? req.externalUrl().trim() : null);
        asset.setObjectKey(hasObject ? req.objectKey().trim() : null);
        asset.setFormat(req.format().trim().toLowerCase());
        asset.setDurationMs(req.durationMs());
        asset.setChecksumSha256(req.checksumSha256() == null ? null : req.checksumSha256().toLowerCase());
        asset.setLicenseName(req.licenseName().trim());
        asset.setLicenseUrl(req.licenseUrl());
        asset.setAttribution(req.attribution().trim());
        asset.setAttributionId(req.attributionId());
        asset.setVerificationStatus(AudioVerificationStatus.PENDING);
        asset.setCreatedBy(actor.id());
        AudioAsset saved = assetRepository.save(asset);
        List<AudioSegment> segments = new ArrayList<>();
        for (SegmentRequest sr : req.segments()) {
            AudioSegment seg = new AudioSegment();
            seg.setAssetId(saved.getId());
            seg.setReciterId(saved.getReciterId());
            seg.setEditionId(saved.getEditionId());
            seg.setRiwayahId(saved.getRiwayahId());
            seg.setSurahNumber(saved.getSurahNumber());
            seg.setAyahNumber(sr.ayahNumber());
            seg.setStartOffsetMs(sr.startOffsetMs());
            seg.setEndOffsetMs(sr.endOffsetMs());
            seg.setSegmentUrl(sr.segmentUrl() == null || sr.segmentUrl().isBlank() ? null : sr.segmentUrl().trim());
            segments.add(seg);
        }
        segmentRepository.saveAll(segments);
        auditService.record(actor.id(), actor.keycloakSubject(), "AUDIO_ASSET_CREATED", "AUDIO_ASSET", saved.getId().toString(), null,
                Map.of("reciterId", saved.getReciterId().toString(), "surah", saved.getSurahNumber(), "ayahStart", saved.getAyahStart(),
                        "ayahEnd", saved.getAyahEnd(), "riwayahId", saved.getRiwayahId().toString()), null);
        return toAssetDto(saved, segments);
    }

    private void validateSegments(CreateAssetRequest req, boolean editionKnown) {
        if (req.segments() == null || req.segments().isEmpty()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "At least one audio segment is required.");
        Map<Integer, SegmentRequest> byAyah = new LinkedHashMap<>();
        for (SegmentRequest s : req.segments()) {
            if (s.ayahNumber() < req.ayahStart() || s.ayahNumber() > req.ayahEnd()) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Segment ayah " + s.ayahNumber() + " is outside the asset range.");
            }
            if (s.endOffsetMs() <= s.startOffsetMs()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Segment endOffsetMs must be greater than startOffsetMs.");
            if (byAyah.putIfAbsent(s.ayahNumber(), s) != null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Duplicate segment for ayah " + s.ayahNumber() + ".");
            if (s.segmentUrl() != null && !s.segmentUrl().isBlank() && !s.segmentUrl().trim().toLowerCase().startsWith("https://")) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "segmentUrl must use https.");
            }
        }
        // Overlap check applies to segments that share one audio file. Segments with their own
        // segmentUrl are separate files, so their offsets are independent (e.g. 0..duration each).
        Map<String, List<SegmentRequest>> byFile = new LinkedHashMap<>();
        for (SegmentRequest s : byAyah.values()) {
            String fileKey = s.segmentUrl() == null || s.segmentUrl().isBlank() ? "" : s.segmentUrl().trim();
            byFile.computeIfAbsent(fileKey, k -> new ArrayList<>()).add(s);
        }
        for (List<SegmentRequest> fileSegments : byFile.values()) {
            List<SegmentRequest> ordered = fileSegments.stream().sorted(Comparator.comparingLong(SegmentRequest::startOffsetMs)).toList();
            for (int i = 1; i < ordered.size(); i++) {
                if (ordered.get(i).startOffsetMs() < ordered.get(i - 1).endOffsetMs()) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Audio segments must not overlap in offset ranges.");
                }
            }
        }
        // Contiguity in ayah numbering is required.
        for (int ayah = req.ayahStart(); ayah <= req.ayahEnd(); ayah++) {
            if (!byAyah.containsKey(ayah)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Missing audio segment for ayah " + ayah + ".");
        }
    }

    @Transactional
    public AssetDto verifyAsset(CurrentUser actor, UUID assetId, VerifyRequest req) {
        requireAdmin(actor);
        AudioAsset asset = assetRepository.findById(assetId).orElseThrow(() -> ApiException.notFound("Audio asset"));
        AudioVerificationStatus before = asset.getVerificationStatus();
        asset.setVerificationStatus(req.approved() ? AudioVerificationStatus.VERIFIED : AudioVerificationStatus.REJECTED);
        asset.setVerificationNotes(req.notes());
        asset.setVerifiedBy(actor.id());
        asset.setVerifiedAt(Instant.now());
        AudioAsset saved = assetRepository.save(asset);
        auditService.record(actor.id(), actor.keycloakSubject(), req.approved() ? "AUDIO_ASSET_VERIFIED" : "AUDIO_ASSET_REJECTED",
                "AUDIO_ASSET", assetId.toString(), Map.of("status", before.name()), Map.of("status", saved.getVerificationStatus().name(), "notes", req.notes() == null ? "" : req.notes()), null);
        return toAssetDto(saved, segmentRepository.findByAssetIdOrderBySurahNumberAscAyahNumberAsc(assetId));
    }

    @Transactional(readOnly = true)
    public List<AssetDto> listAssets(CurrentUser actor) {
        requireAdmin(actor);
        return assetRepository.findAll().stream().map(a -> toAssetDto(a, segmentRepository.findByAssetIdOrderBySurahNumberAscAyahNumberAsc(a.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public PlaybackPlan resolvePlayback(CurrentUser actor, UUID editionId, UUID reciterId, int surahNumber, int fromAyah, int toAyah) {
        QuranEdition edition = editionRepository.findById(editionId).orElseThrow(() -> ApiException.notFound("Quran edition"));
        if (edition.getStatus() != com.example.quranplatform.quran.entity.QuranEditionStatus.PUBLISHED && !actor.platformAdmin()) {
            throw ApiException.notFound("Quran edition");
        }
        Reciter reciter = reciterRepository.findById(reciterId).orElseThrow(() -> ApiException.notFound("Reciter"));
        if (!reciter.isActive()) throw ApiException.notFound("Reciter");
        if (fromAyah < 1 || toAyah < fromAyah) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Invalid ayah range.");
        // Validate the requested range against the edition (also enforces Warsh ayah numbering).
        for (int ayah = fromAyah; ayah <= toAyah; ayah++) quranService.requireAyah(editionId, surahNumber, ayah);

        List<AudioAsset> assets = assetRepository.findVerifiedForEdition(editionId, edition.getRiwayahId()).stream()
                .filter(a -> a.getReciterId().equals(reciter.getId()) && a.getSurahNumber() == surahNumber)
                .filter(a -> a.getAyahStart() <= toAyah && a.getAyahEnd() >= fromAyah)
                .toList();
        long ttl = 900;
        List<PlaybackSegment> playback = new ArrayList<>();
        Set<Integer> covered = new LinkedHashSet<>();
        long total = 0;
        if (!assets.isEmpty()) {
            List<UUID> assetIds = assets.stream().map(AudioAsset::getId).toList();
            List<AudioSegment> segments = segmentRepository.findInRange(assetIds, surahNumber, fromAyah, toAyah);
            for (AudioSegment seg : segments) {
                AudioAsset asset = assets.stream().filter(a -> a.getId().equals(seg.getAssetId())).findFirst().orElseThrow();
                String url = seg.getSegmentUrl() != null ? seg.getSegmentUrl()
                        : asset.getExternalUrl() != null ? asset.getExternalUrl()
                        : objectStorage.createDownloadUrl(asset.getObjectKey(), "audio-" + surahNumber + "-" + seg.getAyahNumber(), ttl);
                long duration = seg.getEndOffsetMs() - seg.getStartOffsetMs();
                playback.add(new PlaybackSegment(seg.getAyahNumber(), url, seg.getStartOffsetMs(), seg.getEndOffsetMs(), duration, asset.getId().toString()));
                covered.add(seg.getAyahNumber());
                total += duration;
            }
        }
        List<Integer> missing = new ArrayList<>();
        for (int ayah = fromAyah; ayah <= toAyah; ayah++) if (!covered.contains(ayah)) missing.add(ayah);
        // No verified audio for a range is a normal incomplete plan, not an HTTP 404: the player
        // shows the missing ayahs and keeps ranges with available ayahs playable.
        return new PlaybackPlan(editionId, reciterId, surahNumber, fromAyah, toAyah, missing.isEmpty(), missing, playback, total,
                playback.isEmpty() ? null : playback.get(0));
    }

    private AssetDto toAssetDto(AudioAsset a, List<AudioSegment> segments) {
        return new AssetDto(a.getId(), a.getReciterId(), a.getEditionId(), a.getRiwayahId(), a.getSurahNumber(), a.getAyahStart(),
                a.getAyahEnd(), a.getTitle(), a.getFormat(), a.getExternalUrl(), a.getObjectKey(), a.getDurationMs(), a.getChecksumSha256(),
                a.getLicenseName(), a.getLicenseUrl(), a.getAttribution(), a.getVerificationStatus().name(), a.getVerificationNotes(),
                a.getVerifiedBy(), a.getVerifiedAt(), segments.stream().map(s -> new SegmentDto(s.getId(), s.getAyahNumber(), s.getStartOffsetMs(), s.getEndOffsetMs(), s.getSegmentUrl())).toList());
    }
    private void requireAdmin(CurrentUser actor) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
    }
}
