package com.example.quranplatform.bootstrap;

import com.example.quranplatform.audio.dto.AssetDto;
import com.example.quranplatform.audio.dto.AttributionDto;
import com.example.quranplatform.audio.dto.AttributionRequest;
import com.example.quranplatform.audio.dto.CreateAssetRequest;
import com.example.quranplatform.audio.dto.ReciterDto;
import com.example.quranplatform.audio.dto.ReciterRequest;
import com.example.quranplatform.audio.dto.SegmentRequest;
import com.example.quranplatform.audio.entity.AudioAsset;
import com.example.quranplatform.audio.entity.AudioSourceAttribution;
import com.example.quranplatform.audio.entity.Reciter;
import com.example.quranplatform.audio.provider.EveryAyahWarshCatalog;
import com.example.quranplatform.audio.repository.AudioAssetRepository;
import com.example.quranplatform.audio.repository.AudioAttributionRepository;
import com.example.quranplatform.audio.repository.ReciterRepository;
import com.example.quranplatform.audio.service.AudioService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.quran.dto.SurahDto;
import com.example.quranplatform.quran.entity.QuranEdition;
import com.example.quranplatform.quran.entity.QuranEditionStatus;
import com.example.quranplatform.quran.entity.QuranRiwayah;
import com.example.quranplatform.quran.provider.FreeWarshArchiveSource;
import com.example.quranplatform.quran.repository.QuranEditionRepository;
import com.example.quranplatform.quran.repository.QuranRiwayahRepository;
import com.example.quranplatform.quran.service.QuranImportService;
import com.example.quranplatform.quran.service.QuranService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuranSeedServiceImplTest {
    private final QuranRiwayahRepository riwayahRepository = mock(QuranRiwayahRepository.class);
    private final QuranEditionRepository editionRepository = mock(QuranEditionRepository.class);
    private final AudioService audioService = mock(AudioService.class);
    private final ReciterRepository reciterRepository = mock(ReciterRepository.class);
    private final AudioAssetRepository audioAssetRepository = mock(AudioAssetRepository.class);
    private final AudioAttributionRepository audioAttributionRepository = mock(AudioAttributionRepository.class);
    private final EveryAyahWarshCatalog catalog = mock(EveryAyahWarshCatalog.class);
    private final QuranService quranService = mock(QuranService.class);

    private final UUID editionId = UUID.randomUUID();
    private final UUID riwayahId = UUID.randomUUID();
    private final UUID reciterId = UUID.randomUUID();
    private final UUID attributionId = UUID.randomUUID();
    private AppProperties properties;
    private AppProperties.Quran.FreeWarshAudio.ReciterSource reciterCfg;
    private QuranSeedServiceImpl service;

    @BeforeEach
    void setUp() {
        properties = new AppProperties();
        properties.getQuran().setAutoImportFreeWarshAudio(true);
        properties.getQuran().getFreeWarsh().setEditionCode("kfgqpc-warsh-v2-1");
        AppProperties.Quran.FreeWarshAudio audioCfg = properties.getQuran().getFreeWarshAudio();
        audioCfg.setSourceName("EveryAyah.com");
        audioCfg.setSourceUrl("https://everyayah.com/");
        audioCfg.setLicenseName("Non-commercial");
        audioCfg.setLicenseUrl("https://example.test/rights");
        reciterCfg = new AppProperties.Quran.FreeWarshAudio.ReciterSource();
        reciterCfg.setCode("ibrahim-al-dosary-warsh");
        reciterCfg.setNameAr("إبراهيم الدوسري (ورش)");
        reciterCfg.setNameEn("Ibrahim Al-Dosary (Warsh)");
        reciterCfg.setDescription("test reciter");
        reciterCfg.setSourceBaseUrl("https://everyayah.com/data/warsh/warsh_ibrahim_aldosary_128kbps/");
        reciterCfg.setBitrateKbps(128);
        reciterCfg.setHafsNumbered(true);
        reciterCfg.setAttributionText("Recitation by Sheikh Ibrahim Al-Dosary via EveryAyah.com.");
        audioCfg.setReciters(List.of(reciterCfg));

        QuranEdition edition = new QuranEdition();
        edition.setId(editionId);
        edition.setCode("kfgqpc-warsh-v2-1");
        edition.setStatus(QuranEditionStatus.PUBLISHED);
        edition.setRiwayahId(riwayahId);
        when(editionRepository.findByCodeIgnoreCase("kfgqpc-warsh-v2-1")).thenReturn(Optional.of(edition));
        QuranRiwayah riwayah = new QuranRiwayah();
        riwayah.setId(riwayahId);
        riwayah.setCode("WARSH");
        when(riwayahRepository.findByCodeIgnoreCase("WARSH")).thenReturn(Optional.of(riwayah));
        when(audioAssetRepository.findVerifiedForEdition(editionId, riwayahId)).thenReturn(List.of());
        when(audioAttributionRepository.findFirstBySourceNameAndAttributionTextAndVerifiedAtIsNotNull(any(), any()))
                .thenReturn(Optional.empty());

        service = new QuranSeedServiceImpl(riwayahRepository, editionRepository, mock(QuranImportService.class),
                mock(FreeWarshArchiveSource.class), audioService, reciterRepository, audioAssetRepository,
                audioAttributionRepository, catalog, quranService, properties);
    }

    @Test
    void hafsNumberedReciterMapsAlignedAyahsAcrossSurahsAndCarriesAttribution() {
        when(quranService.listSurahs(any(), eq(editionId))).thenReturn(List.of(
                surah(1, 7), surah(10, 2), surah(114, 3)));
        when(catalog.load(reciterCfg)).thenReturn(Map.ofEntries(
                track(1, 2, 16000), track(1, 3, 16000), track(1, 4, 16000), track(1, 5, 16000),
                track(1, 6, 16000),
                track(10, 1, 16000), track(10, 2, 32000),
                track(114, 1, 16000), track(114, 2, 16000), track(114, 3, 16000)));
        when(reciterRepository.findByCodeIgnoreCase(reciterCfg.getCode())).thenReturn(Optional.empty());
        when(audioService.createReciter(any(), any())).thenReturn(new ReciterDto(reciterId, reciterCfg.getCode(),
                reciterCfg.getNameAr(), reciterCfg.getNameEn(), reciterCfg.getDescription(), true));
        Reciter reciter = new Reciter();
        reciter.setId(reciterId);
        reciter.setCode(reciterCfg.getCode());
        when(reciterRepository.findById(reciterId)).thenReturn(Optional.of(reciter));
        AttributionDto attribution = new AttributionDto(attributionId, "EveryAyah.com", "https://everyayah.com/",
                "Non-commercial", "https://example.test/rights", reciterCfg.getAttributionText(), "notes", null,
                Instant.now());
        when(audioService.createAttribution(any(), any())).thenReturn(attribution);
        when(audioService.verifyAttribution(any(), any())).thenReturn(attribution);
        when(audioService.createAsset(any(), any())).thenAnswer(invocation -> {
            CreateAssetRequest request = invocation.getArgument(1);
            return new AssetDto(UUID.randomUUID(), reciterId, editionId, riwayahId, request.surahNumber(),
                    request.ayahStart(), request.ayahEnd(), request.title(), "mp3", null, null, request.durationMs(),
                    null, request.licenseName(), request.licenseUrl(), request.attribution(), "VERIFIED", null, null,
                    null, List.of());
        });

        service.seedFreeWarshAudioIfEnabled();

        ArgumentCaptor<CreateAssetRequest> assets = ArgumentCaptor.forClass(CreateAssetRequest.class);
        verify(audioService, times(3)).createAsset(any(), assets.capture());
        assertThat(assets.getAllValues()).extracting(CreateAssetRequest::surahNumber).containsExactly(1, 10, 114);
        assertThat(assets.getAllValues()).allSatisfy(req -> {
            assertThat(req.attributionId()).isEqualTo(attributionId);
            assertThat(req.attribution()).isEqualTo(reciterCfg.getAttributionText());
            assertThat(req.editionId()).isEqualTo(editionId);
        });

        CreateAssetRequest surah1 = assets.getAllValues().get(0);
        assertThat(surah1.ayahStart()).isEqualTo(1);
        assertThat(surah1.ayahEnd()).isEqualTo(5);
        assertThat(surah1.title()).contains("(1–5)");
        assertThat(surah1.durationMs()).isEqualTo(7500);
        assertThat(surah1.segments()).extracting(SegmentRequest::ayahNumber).containsExactly(1, 2, 3, 4, 5);
        assertThat(surah1.segments()).extracting(SegmentRequest::segmentUrl).containsExactly(
                "https://everyayah.com/data/warsh/test/001002.mp3",
                "https://everyayah.com/data/warsh/test/001003.mp3",
                "https://everyayah.com/data/warsh/test/001004.mp3",
                "https://everyayah.com/data/warsh/test/001005.mp3",
                "https://everyayah.com/data/warsh/test/001006.mp3");

        CreateAssetRequest surah10 = assets.getAllValues().get(1);
        assertThat(surah10.ayahStart()).isEqualTo(1);
        assertThat(surah10.ayahEnd()).isEqualTo(2);
        assertThat(surah10.durationMs()).isEqualTo(3000);
        assertThat(surah10.segments()).hasSize(2);
        assertThat(surah10.segments().get(0).ayahNumber()).isEqualTo(1);
        assertThat(surah10.segments().get(0).segmentUrl()).endsWith("/010001.mp3");
        assertThat(surah10.segments().get(0).endOffsetMs()).isEqualTo(1500);
        assertThat(surah10.segments().get(1).segmentUrl()).endsWith("/010002.mp3");
        verify(audioService).createReciter(any(), any(ReciterRequest.class));
        verify(audioService).createAttribution(any(), any(AttributionRequest.class));
        verify(catalog).load(reciterCfg);
    }

    @Test
    void alreadySeededReciterSkipsDownloadAndAttribution() {
        Reciter reciter = new Reciter();
        reciter.setId(reciterId);
        reciter.setCode(reciterCfg.getCode());
        when(reciterRepository.findByCodeIgnoreCase(reciterCfg.getCode())).thenReturn(Optional.of(reciter));
        when(audioAssetRepository.findVerifiedForEdition(editionId, riwayahId)).thenReturn(List.of(
                asset(10, 1, 2), asset(1, 1, 5)));
        when(quranService.listSurahs(any(), eq(editionId))).thenReturn(List.of(surah(10, 2), surah(1, 7)));

        service.seedFreeWarshAudioIfEnabled();

        verify(catalog, never()).load(any());
        verify(audioService, never()).createAsset(any(), any());
        verify(audioService, never()).createReciter(any(), any());
        verify(audioService, never()).createAttribution(any(), any());
        verify(audioAssetRepository, never()).save(any());
    }

    @Test
    void warshNumberedReciterSkipsConfiguredAndMismatchedSurahs() {
        reciterCfg.setHafsNumbered(false);
        reciterCfg.setSkipSurahs(List.of(26));
        Reciter reciter = new Reciter();
        reciter.setId(reciterId);
        reciter.setCode(reciterCfg.getCode());
        when(reciterRepository.findByCodeIgnoreCase(reciterCfg.getCode())).thenReturn(Optional.of(reciter));
        AudioSourceAttribution attribution = new AudioSourceAttribution();
        attribution.setId(attributionId);
        when(audioAttributionRepository
                .findFirstBySourceNameAndAttributionTextAndVerifiedAtIsNotNull(any(), any()))
                .thenReturn(Optional.of(attribution));
        when(quranService.listSurahs(any(), eq(editionId))).thenReturn(List.of(
                surah(26, 3), surah(10, 2), surah(114, 3)));
        when(catalog.load(reciterCfg)).thenReturn(Map.ofEntries(
                track(10, 1, 16000),
                track(114, 1, 16000), track(114, 2, 16000), track(114, 3, 16000)));
        when(audioService.createAsset(any(), any())).thenAnswer(invocation -> {
            CreateAssetRequest request = invocation.getArgument(1);
            return new AssetDto(UUID.randomUUID(), reciterId, editionId, riwayahId, request.surahNumber(),
                    request.ayahStart(), request.ayahEnd(), request.title(), "mp3", null, null, request.durationMs(),
                    null, request.licenseName(), request.licenseUrl(), request.attribution(), "VERIFIED", null, null,
                    null, List.of());
        });

        service.seedFreeWarshAudioIfEnabled();

        ArgumentCaptor<CreateAssetRequest> assets = ArgumentCaptor.forClass(CreateAssetRequest.class);
        verify(audioService, times(1)).createAsset(any(), assets.capture());
        assertThat(assets.getValue().surahNumber()).isEqualTo(114);
        assertThat(assets.getValue().segments()).extracting(SegmentRequest::segmentUrl).containsExactly(
                "https://everyayah.com/data/warsh/test/114001.mp3",
                "https://everyayah.com/data/warsh/test/114002.mp3",
                "https://everyayah.com/data/warsh/test/114003.mp3");
    }

    private AudioAsset asset(int surah, int from, int to) {
        AudioAsset a = new AudioAsset();
        a.setReciterId(reciterId);
        a.setSurahNumber(surah);
        a.setAyahStart(from);
        a.setAyahEnd(to);
        return a;
    }

    private SurahDto surah(int number, int ayahCount) {
        return new SurahDto(UUID.randomUUID(), editionId, number, "س" + number, "Surah " + number, ayahCount);
    }

    private static Map.Entry<String, EveryAyahWarshCatalog.Track> track(int surah, int ayah, long bytes) {
        String code = String.format("%03d%03d", surah, ayah);
        return Map.entry(code, new EveryAyahWarshCatalog.Track(code, surah, ayah, bytes,
                "https://everyayah.com/data/warsh/test/" + code + ".mp3", 1500));
    }
}
