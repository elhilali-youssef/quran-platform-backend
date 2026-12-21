package com.example.quranplatform.audio.service.impl;

import com.example.quranplatform.audio.dto.PlaybackPlan;
import com.example.quranplatform.audio.dto.ReciterDto;
import com.example.quranplatform.audio.entity.Reciter;
import com.example.quranplatform.audio.mapper.AudioMapper;
import com.example.quranplatform.audio.repository.AudioAssetRepository;
import com.example.quranplatform.audio.repository.AudioAttributionRepository;
import com.example.quranplatform.audio.repository.AudioSegmentRepository;
import com.example.quranplatform.audio.repository.ReciterRepository;
import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.storage.ObjectStorage;
import com.example.quranplatform.quran.entity.QuranEdition;
import com.example.quranplatform.quran.entity.QuranEditionStatus;
import com.example.quranplatform.quran.repository.QuranEditionRepository;
import com.example.quranplatform.quran.repository.QuranRiwayahRepository;
import com.example.quranplatform.quran.service.QuranService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AudioServiceImplTest {
    @Test
    void resolvePlaybackReturnsIncompletePlanInsteadOf404WhenRangeHasNoAudio() {
        ReciterRepository reciterRepository = mock(ReciterRepository.class);
        AudioAssetRepository assetRepository = mock(AudioAssetRepository.class);
        AudioSegmentRepository segmentRepository = mock(AudioSegmentRepository.class);
        QuranEditionRepository editionRepository = mock(QuranEditionRepository.class);
        QuranService quranService = mock(QuranService.class);

        AudioServiceImpl service = new AudioServiceImpl(reciterRepository, assetRepository, segmentRepository,
                mock(AudioAttributionRepository.class), editionRepository, mock(QuranRiwayahRepository.class),
                quranService, mock(ObjectStorage.class), mock(AuditService.class), mock(AudioMapper.class));

        UUID editionId = UUID.randomUUID();
        UUID riwayahId = UUID.randomUUID();
        UUID reciterId = UUID.randomUUID();
        QuranEdition edition = new QuranEdition();
        edition.setId(editionId);
        edition.setRiwayahId(riwayahId);
        edition.setStatus(QuranEditionStatus.PUBLISHED);
        Reciter reciter = new Reciter();
        reciter.setId(reciterId);
        reciter.setActive(true);
        when(editionRepository.findById(editionId)).thenReturn(Optional.of(edition));
        when(reciterRepository.findById(reciterId)).thenReturn(Optional.of(reciter));
        when(assetRepository.findVerifiedForEdition(editionId, riwayahId)).thenReturn(List.of());
        CurrentUser reader = new CurrentUser(UUID.randomUUID(), "sub", "reader@test.local", "Reader",
                Set.of(), false);

        PlaybackPlan plan = service.resolvePlayback(reader, editionId, reciterId, 1, 6, 7);

        assertThat(plan.complete()).isFalse();
        assertThat(plan.missingAyahs()).containsExactly(6, 7);
        assertThat(plan.segments()).isEmpty();
        assertThat(plan.totalDurationMs()).isZero();
        assertThat(plan.nextSegment()).isNull();
    }

    @Test
    void adminReciterListRequiresAdminAndReturnsAllReciters() {
        ReciterRepository reciterRepository = mock(ReciterRepository.class);
        AudioMapper mapper = mock(AudioMapper.class);
        AudioServiceImpl service = new AudioServiceImpl(reciterRepository, mock(AudioAssetRepository.class),
                mock(AudioSegmentRepository.class), mock(AudioAttributionRepository.class),
                mock(QuranEditionRepository.class), mock(QuranRiwayahRepository.class), mock(QuranService.class),
                mock(ObjectStorage.class), mock(AuditService.class), mapper);

        UUID inactiveId = UUID.randomUUID();
        Reciter inactive = new Reciter();
        inactive.setId(inactiveId);
        inactive.setCode("inactive-reciter");
        inactive.setNameAr("قارئ");
        inactive.setNameEn("Inactive Reciter");
        inactive.setActive(false);
        when(reciterRepository.findAllByOrderByNameArAsc()).thenReturn(List.of(inactive));
        when(mapper.toReciterDto(inactive)).thenReturn(
                new ReciterDto(inactiveId, "inactive-reciter", "قارئ", "Inactive Reciter", null, false));

        CurrentUser admin = new CurrentUser(UUID.randomUUID(), "sub-admin", "admin@test.local", "Admin",
                Set.of("ROLE_PLATFORM_ADMIN"), true);
        CurrentUser reader = new CurrentUser(UUID.randomUUID(), "sub-reader", "reader@test.local", "Reader",
                Set.of(), false);

        List<ReciterDto> result = service.listAllReciters(admin);
        assertThat(result).singleElement().satisfies(dto -> {
            assertThat(dto.id()).isEqualTo(inactiveId);
            assertThat(dto.active()).isFalse();
        });
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.listAllReciters(reader))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo("FORBIDDEN");
    }
}
