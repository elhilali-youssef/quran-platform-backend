package com.example.quranplatform.bootstrap;

import com.example.quranplatform.audio.dto.AttributionRequest;
import com.example.quranplatform.audio.dto.CreateAssetRequest;
import com.example.quranplatform.audio.dto.ReciterRequest;
import com.example.quranplatform.audio.dto.SegmentRequest;
import com.example.quranplatform.audio.dto.VerifyRequest;
import com.example.quranplatform.audio.entity.AudioAsset;
import com.example.quranplatform.audio.entity.AudioSourceAttribution;
import com.example.quranplatform.audio.entity.Reciter;
import com.example.quranplatform.audio.provider.EveryAyahWarshCatalog;
import com.example.quranplatform.audio.provider.WarshAyahMapping;
import com.example.quranplatform.audio.repository.AudioAssetRepository;
import com.example.quranplatform.audio.repository.AudioAttributionRepository;
import com.example.quranplatform.audio.repository.ReciterRepository;
import com.example.quranplatform.audio.service.AudioService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.quran.dto.ImportCommand;
import com.example.quranplatform.quran.dto.ImportResult;
import com.example.quranplatform.quran.dto.SurahDto;
import com.example.quranplatform.quran.entity.QuranEdition;
import com.example.quranplatform.quran.entity.QuranEditionStatus;
import com.example.quranplatform.quran.entity.QuranRiwayah;
import com.example.quranplatform.quran.repository.QuranEditionRepository;
import com.example.quranplatform.quran.repository.QuranRiwayahRepository;
import com.example.quranplatform.quran.provider.FreeWarshArchiveSource;
import com.example.quranplatform.quran.service.QuranImportService;
import com.example.quranplatform.quran.service.QuranService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuranSeedServiceImpl implements QuranSeedService {
    private static final Logger log = LoggerFactory.getLogger(QuranSeedServiceImpl.class);
    private final QuranRiwayahRepository riwayahRepository;
    private final QuranEditionRepository editionRepository;
    private final QuranImportService quranImportService;
    private final FreeWarshArchiveSource freeWarshArchiveSource;
    private final AudioService audioService;
    private final ReciterRepository reciterRepository;
    private final AudioAssetRepository audioAssetRepository;
    private final AudioAttributionRepository audioAttributionRepository;
    private final EveryAyahWarshCatalog everyAyahWarshCatalog;
    private final QuranService quranService;
    private final AppProperties properties;

    @Transactional
    public void seedRiwayat() {
        if (riwayahRepository.findByCodeIgnoreCase("WARSH").isEmpty()) {
            QuranRiwayah warsh = new QuranRiwayah();
            warsh.setCode("WARSH");
            warsh.setNameAr("رواية ورش عن نافع");
            warsh.setNameEn("Warsh 'an Nafi'");
            warsh.setDescription("رواية ورش عن نافع من طريق الأزرق؛ لا تُستورد نصوصها إلا من مصدر موثّق ومرخّص.");
            warsh.setActive(true);
            riwayahRepository.save(warsh);
            log.info("Seeded WARSH riwayah");
        }
    }

    @Transactional
    public void seedSyntheticEditionIfEnabled() {
        if (!properties.getQuran().isAllowSyntheticProvider()) return;
        String code = "synthetic-test-v1";
        if (editionRepository.findByCodeIgnoreCase(code).isPresent()) return;
        seedRiwayat();
        UUID systemId = UUID.nameUUIDFromBytes("system:seed".getBytes(StandardCharsets.UTF_8));
        CurrentUser systemActor = new CurrentUser(systemId, "system:seed", "system@local.invalid", "System Seeder",
                Set.of(), true);
        ImportCommand cmd = new ImportCommand(
                "synthetic-test", code, "نسخة اختبارية (نص اصطناعي وليس قرآناً)", "WARSH",
                "synthetic-1", "Synthetic test fixture (non-Quranic data)", "1", null,
                "CC0-1.0 (synthetic test fixture)", null,
                "بيانات اختبارية اصطناعية وليست نصاً قرآنياً — Synthetic fixture, NOT Quran text",
                "3");
        byte[] fixture = "{\"synthetic\":true,\"note\":\"NOT QURAN TEXT\"}".getBytes(StandardCharsets.UTF_8);
        ImportResult result = quranImportService.importDataset(systemActor, fixture, cmd);
        if (result.passed()) {
            quranImportService.publish(systemActor, result.dataset().id());
            log.info("Seeded synthetic non-Quran test edition {} (dataset {})", code, result.dataset().id());
        } else {
            log.warn("Synthetic edition was not published because validation failed: {}", result.dataset().validationReport());
        }
    }

    public void seedFreeWarshEditionIfEnabled() {
        if (!properties.getQuran().isAutoImportFreeWarsh()) return;
        AppProperties.Quran.FreeWarsh cfg = properties.getQuran().getFreeWarsh();
        String code = cfg.getEditionCode();
        if (editionRepository.findByCodeIgnoreCase(code).isPresent()) return;
        seedRiwayat();
        byte[] datasetJson = freeWarshArchiveSource.loadDatasetJson();
        UUID systemId = UUID.nameUUIDFromBytes("system:seed".getBytes(StandardCharsets.UTF_8));
        CurrentUser systemActor = new CurrentUser(systemId, "system:seed", "system@local.invalid", "System Seeder",
                Set.of(), true);
        ImportCommand cmd = new ImportCommand(
                "kfgqpc-warsh-json", code, "مصحف المدينة برواية ورش عن نافع — مجمع الملك فهد (٢٫١)", "WARSH",
                "2.1", "King Fahd Glorious Quran Printing Complex (KFGQPC)", "UthmanicWarsh_v2-1 (2022-09-07)",
                cfg.getSourceUrl(),
                "KFGQPC Digital Mushaf Usage Rights (free use in websites and software)",
                "https://github.com/quran-ws/quran-text/blob/main/LICENSE",
                "المصحف المدني برواية ورش — مجمع الملك فهد لطباعة المصحف الشريف (KFGQPC). Free mirror and checksum via quran.ws.",
                String.valueOf(properties.getQuran().getExpectedWarshAyahs()));
        ImportResult result = quranImportService.importDataset(systemActor, datasetJson, cmd);
        if (result.passed()) {
            quranImportService.publish(systemActor, result.dataset().id());
            log.info("Seeded free KFGQPC Warsh edition {} (dataset {}, ayahs {})", code, result.dataset().id(), result.dataset().totalAyahs());
        } else {
            log.warn("Free KFGQPC Warsh edition was not published because validation failed: {}", result.dataset().validationReport());
        }
    }

    public void seedFreeWarshAudioIfEnabled() {
        if (!properties.getQuran().isAutoImportFreeWarshAudio()) return;
        AppProperties.Quran.FreeWarshAudio audioCfg = properties.getQuran().getFreeWarshAudio();
        QuranEdition edition = editionRepository.findByCodeIgnoreCase(properties.getQuran().getFreeWarsh().getEditionCode()).orElse(null);
        if (edition == null || edition.getStatus() != QuranEditionStatus.PUBLISHED) {
            log.info("Free Warsh edition is not published; skipping free Warsh audio seed.");
            return;
        }
        QuranRiwayah riwayah = riwayahRepository.findByCodeIgnoreCase("WARSH").orElse(null);
        if (riwayah == null) return;
        if (audioCfg.getReciters().isEmpty()) {
            log.warn("No EveryAyah Warsh reciters are configured; skipping free Warsh audio seed.");
            return;
        }
        UUID systemId = UUID.nameUUIDFromBytes("system:seed".getBytes(StandardCharsets.UTF_8));
        CurrentUser systemActor = new CurrentUser(systemId, "system:seed", "system@local.invalid", "System Seeder",
                Set.of(), true);
        int totalSeeded = 0;
        List<String> summaries = new ArrayList<>();
        for (AppProperties.Quran.FreeWarshAudio.ReciterSource reciterCfg : audioCfg.getReciters()) {
            try {
                int seeded = seedReciterAudio(systemActor, edition, riwayah, audioCfg, reciterCfg);
                totalSeeded += seeded;
                summaries.add(reciterCfg.getCode() + "=" + seeded);
            } catch (Exception ex) {
                log.error("Seeding free EveryAyah Warsh audio for reciter '{}' failed and was skipped", reciterCfg.getCode(), ex);
            }
        }
        log.info("Seeded free EveryAyah Warsh audio: {} new audio asset(s) [{}]", totalSeeded, String.join(", ", summaries));
    }

    private int seedReciterAudio(CurrentUser actor, QuranEdition edition, QuranRiwayah riwayah,
                                 AppProperties.Quran.FreeWarshAudio sourceCfg,
                                 AppProperties.Quran.FreeWarshAudio.ReciterSource cfg) {
        String reciterCode = requireText(cfg.getCode(), "code");
        Reciter reciter = reciterRepository.findByCodeIgnoreCase(reciterCode).orElse(null);
        UUID reciterId = reciter == null ? null : reciter.getId();
        Map<Integer, List<AudioAsset>> existingBySurah = reciterId == null ? Map.of()
                : audioAssetRepository.findVerifiedForEdition(edition.getId(), riwayah.getId()).stream()
                .filter(a -> reciterId.equals(a.getReciterId()))
                .collect(Collectors.groupingBy(AudioAsset::getSurahNumber));
        List<Integer> skippedSurahs = new ArrayList<>(cfg.getSkipSurahs());
        List<SurahDto> pending = new ArrayList<>();
        for (SurahDto surah : quranService.listSurahs(actor, edition.getId())) {
            int n = surah.surahNumber();
            if (cfg.getSkipSurahs().contains(n)) continue;
            List<AudioAsset> existing = existingBySurah.getOrDefault(n, List.of());
            if (cfg.isHafsNumbered()) {
                boolean missingRun = mappedRanges(n, surah.ayahCount()).stream()
                        .anyMatch(run -> !isCovered(existing, run[0], run[1]));
                if (missingRun) pending.add(surah);
            } else if (!isCovered(existing, 1, surah.ayahCount())) {
                pending.add(surah);
            }
        }
        if (pending.isEmpty()) {
            log.info("Free EveryAyah Warsh audio for '{}' already covers all eligible surahs/ayahs; skipping download.",
                    reciterCode);
            return 0;
        }

        Map<String, EveryAyahWarshCatalog.Track> tracks = everyAyahWarshCatalog.load(cfg);
        Map<Integer, Long> filesBySurah = tracks.values().stream()
                .collect(Collectors.groupingBy(EveryAyahWarshCatalog.Track::surahNumber, Collectors.counting()));
        if (reciter == null) {
            var created = audioService.createReciter(actor, new ReciterRequest(reciterCode,
                    requireText(cfg.getNameAr(), "nameAr"), requireText(cfg.getNameEn(), "nameEn"),
                    requireText(cfg.getDescription(), "description")));
            reciter = reciterRepository.findById(created.id()).orElseThrow();
        }
        String attributionText = requireText(cfg.getAttributionText(), "attributionText");
        AudioSourceAttribution existingAttribution = audioAttributionRepository
                .findFirstBySourceNameAndAttributionTextAndVerifiedAtIsNotNull(sourceCfg.getSourceName(), attributionText)
                .orElse(null);
        UUID attributionId;
        if (existingAttribution != null) {
            attributionId = existingAttribution.getId();
        } else {
            var attribution = audioService.createAttribution(actor, new AttributionRequest(
                    sourceCfg.getSourceName(), sourceCfg.getSourceUrl(), sourceCfg.getLicenseName(),
                    sourceCfg.getLicenseUrl(), attributionText, sourceCfg.getNotes()));
            attributionId = audioService.verifyAttribution(actor, attribution.id()).id();
        }

        int seeded = 0;
        int mappedAyahs = 0;
        int unmappedAyahs = 0;
        for (SurahDto surah : pending) {
            int n = surah.surahNumber();
            int count = surah.ayahCount();
            String prefix = String.format("%03d", n);
            List<AudioAsset> existingForSurah = existingBySurah.getOrDefault(n, List.of());
            if (cfg.isHafsNumbered()) {
                Map<Integer, Integer> mapping = WarshAyahMapping.forSurah(n);
                int mappedInSurah = 0;
                List<Run> runs = new ArrayList<>();
                List<SegmentRequest> runSegments = new ArrayList<>();
                int runStart = -1;
                int runLast = -1;
                long runDuration = 0;
                for (Map.Entry<Integer, Integer> entry : mapping.entrySet()) {
                    int warshAyah = entry.getKey();
                    if (warshAyah > count) continue;
                    EveryAyahWarshCatalog.Track track = tracks.get(prefix + String.format("%03d", entry.getValue()));
                    boolean gap = runLast >= 0 && warshAyah != runLast + 1;
                    if (track == null || gap) {
                        if (!runSegments.isEmpty()) {
                            runs.add(new Run(runStart, runLast, List.copyOf(runSegments), runDuration));
                            runSegments.clear();
                            runStart = -1;
                            runLast = -1;
                            runDuration = 0;
                        }
                    }
                    if (track == null) continue;
                    mappedInSurah++;
                    if (runStart < 0) runStart = warshAyah;
                    runSegments.add(new SegmentRequest(warshAyah, 0, track.estimatedDurationMs(), track.url()));
                    runDuration += track.estimatedDurationMs();
                    runLast = warshAyah;
                }
                if (!runSegments.isEmpty()) {
                    runs.add(new Run(runStart, runLast, List.copyOf(runSegments), runDuration));
                }
                mappedAyahs += mappedInSurah;
                unmappedAyahs += Math.max(0, count - mappedInSurah);
                for (Run run : runs) {
                    if (isCovered(existingForSurah, run.start(), run.end())) continue;
                    seeded += createAssetForRun(actor, reciter, edition, riwayah, surah, sourceCfg, cfg,
                            attributionText, attributionId, run);
                }
            } else {
                long filesInSurah = filesBySurah.getOrDefault(n, 0L);
                List<SegmentRequest> segments = new ArrayList<>();
                long totalDuration = 0;
                boolean complete = filesInSurah == count;
                if (complete) {
                    for (int ayah = 1; ayah <= count; ayah++) {
                        EveryAyahWarshCatalog.Track track = tracks.get(prefix + String.format("%03d", ayah));
                        if (track == null) { complete = false; break; }
                        segments.add(new SegmentRequest(ayah, 0, track.estimatedDurationMs(), track.url()));
                        totalDuration += track.estimatedDurationMs();
                    }
                }
                if (!complete) { skippedSurahs.add(n); continue; }
                if (isCovered(existingForSurah, 1, count)) continue;
                seeded += createAssetForRun(actor, reciter, edition, riwayah, surah, sourceCfg, cfg,
                        attributionText, attributionId,
                        new Run(1, count, List.copyOf(segments), totalDuration));
            }
        }
        if (cfg.isHafsNumbered()) {
            log.info("Seeded free EveryAyah Warsh audio for '{}': {} new asset(s); {} ayah(s) mapped 1:1 to Hafs files, {} ayah(s) skipped without a 1:1 mapping",
                    reciterCode, seeded, mappedAyahs, unmappedAyahs);
        } else {
            log.info("Seeded free EveryAyah Warsh audio for '{}': {} new surah(s); skipped {} surah(s) with ayah-numbering mismatch: {}",
                    reciterCode, seeded, skippedSurahs.size(), skippedSurahs);
        }
        return seeded;
    }

    private record Run(int start, int end, List<SegmentRequest> segments, long durationMs) {
    }

    private static List<int[]> mappedRanges(int surahNumber, int maxAyah) {
        List<int[]> ranges = new ArrayList<>();
        int start = -1;
        int last = -1;
        for (int ayah : WarshAyahMapping.forSurah(surahNumber).keySet()) {
            if (ayah > maxAyah) break;
            if (start < 0 || ayah != last + 1) {
                if (start >= 0) ranges.add(new int[]{start, last});
                start = ayah;
            }
            last = ayah;
        }
        if (start >= 0) ranges.add(new int[]{start, last});
        return ranges;
    }

    private static boolean isCovered(List<AudioAsset> assets, int from, int to) {
        return assets.stream().anyMatch(a -> a.getAyahStart() <= from && a.getAyahEnd() >= to);
    }

    private int createAssetForRun(CurrentUser actor, Reciter reciter, QuranEdition edition, QuranRiwayah riwayah,
                                  SurahDto surah, AppProperties.Quran.FreeWarshAudio sourceCfg,
                                  AppProperties.Quran.FreeWarshAudio.ReciterSource cfg, String attributionText,
                                  UUID attributionId, Run run) {
        String title = surah.nameAr() + " — " + cfg.getNameAr();
        if (run.start() != 1 || run.end() != surah.ayahCount()) {
            title += " (" + run.start() + "–" + run.end() + ")";
        }
        var asset = audioService.createAsset(actor, new CreateAssetRequest(
                reciter.getId(), edition.getId(), riwayah.getId(), surah.surahNumber(), run.start(), run.end(),
                title, null, null, "mp3", run.durationMs(), null,
                sourceCfg.getLicenseName(), sourceCfg.getLicenseUrl(), attributionText, attributionId, run.segments()));
        audioService.verifyAsset(actor, asset.id(), new VerifyRequest(true,
                "Auto-verified free Warsh audio for " + cfg.getCode() + " from EveryAyah.com (non-commercial; attribution recorded)."));
        return 1;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Free Warsh audio configuration field '" + field + "' is required.");
        }
        return value.trim();
    }
}
