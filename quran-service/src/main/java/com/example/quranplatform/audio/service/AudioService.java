package com.example.quranplatform.audio.service;

import com.example.quranplatform.audio.dto.AssetDto;
import com.example.quranplatform.audio.dto.AttributionDto;
import com.example.quranplatform.audio.dto.AttributionRequest;
import com.example.quranplatform.audio.dto.CreateAssetRequest;
import com.example.quranplatform.audio.dto.PlaybackPlan;
import com.example.quranplatform.audio.dto.ReciterDto;
import com.example.quranplatform.audio.dto.ReciterRequest;
import com.example.quranplatform.audio.dto.VerifyRequest;
import com.example.quranplatform.common.security.CurrentUser;

import java.util.List;
import java.util.UUID;

public interface AudioService {
    ReciterDto createReciter(CurrentUser actor, ReciterRequest req);
    ReciterDto setReciterActive(CurrentUser actor, UUID reciterId, boolean active);
    List<ReciterDto> listReciters(CurrentUser actor, UUID editionId);
    List<ReciterDto> listAllReciters(CurrentUser actor);
    AttributionDto createAttribution(CurrentUser actor, AttributionRequest req);
    AttributionDto verifyAttribution(CurrentUser actor, UUID attributionId);
    List<AttributionDto> listAttributions(CurrentUser actor);
    AssetDto createAsset(CurrentUser actor, CreateAssetRequest req);
    AssetDto verifyAsset(CurrentUser actor, UUID assetId, VerifyRequest req);
    List<AssetDto> listAssets(CurrentUser actor);
    PlaybackPlan resolvePlayback(CurrentUser actor, UUID editionId, UUID reciterId, int surahNumber, int fromAyah, int toAyah);
}
