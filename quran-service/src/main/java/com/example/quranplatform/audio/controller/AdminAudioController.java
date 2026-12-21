package com.example.quranplatform.audio.controller;

import com.example.quranplatform.audio.dto.AssetDto;
import com.example.quranplatform.audio.dto.AttributionDto;
import com.example.quranplatform.audio.dto.AttributionRequest;
import com.example.quranplatform.audio.dto.CreateAssetRequest;
import com.example.quranplatform.audio.dto.ReciterDto;
import com.example.quranplatform.audio.dto.ReciterRequest;
import com.example.quranplatform.audio.dto.VerifyRequest;
import com.example.quranplatform.audio.service.AudioService;
import com.example.quranplatform.common.security.CurrentUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/quran")
@RequiredArgsConstructor
@Tag(name = "Admin - Quran audio metadata")
public class AdminAudioController {
    private final AudioService service;
    private final CurrentUserService currentUserService;

    @GetMapping("/reciters")
    public List<ReciterDto> reciters() {
        return service.listAllReciters(currentUserService.requirePlatformAdmin());
    }

    @PostMapping("/reciters")
    public ReciterDto createReciter(@Valid @RequestBody ReciterRequest request) {
        return service.createReciter(currentUserService.requirePlatformAdmin(), request);
    }

    @PostMapping("/reciters/{reciterId}/active")
    public ReciterDto setReciterActive(@PathVariable UUID reciterId, @RequestParam boolean active) {
        return service.setReciterActive(currentUserService.requirePlatformAdmin(), reciterId, active);
    }

    @PostMapping("/audio-attributions")
    public AttributionDto createAttribution(@Valid @RequestBody AttributionRequest request) {
        return service.createAttribution(currentUserService.requirePlatformAdmin(), request);
    }

    @PostMapping("/audio-attributions/{attributionId}/verify")
    public AttributionDto verifyAttribution(@PathVariable UUID attributionId) {
        return service.verifyAttribution(currentUserService.requirePlatformAdmin(), attributionId);
    }

    @GetMapping("/audio-attributions")
    public List<AttributionDto> attributions() {
        return service.listAttributions(currentUserService.requirePlatformAdmin());
    }

    @PostMapping("/audio-assets")
    public AssetDto createAsset(@Valid @RequestBody CreateAssetRequest request) {
        return service.createAsset(currentUserService.requirePlatformAdmin(), request);
    }

    @PostMapping("/audio-assets/{assetId}/verify")
    public AssetDto verifyAsset(@PathVariable UUID assetId, @Valid @RequestBody VerifyRequest request) {
        return service.verifyAsset(currentUserService.requirePlatformAdmin(), assetId, request);
    }

    @GetMapping("/audio-assets")
    public List<AssetDto> assets() {
        return service.listAssets(currentUserService.requirePlatformAdmin());
    }
}
