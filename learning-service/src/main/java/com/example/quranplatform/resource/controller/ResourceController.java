package com.example.quranplatform.resource.controller;

import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.resource.dto.CompleteUploadRequest;
import com.example.quranplatform.resource.dto.DownloadDto;
import com.example.quranplatform.resource.dto.ResourceDto;
import com.example.quranplatform.resource.dto.UploadIntentDto;
import com.example.quranplatform.resource.dto.UploadIntentRequest;
import com.example.quranplatform.resource.service.ResourceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/resources")
@RequiredArgsConstructor
@Tag(name = "Resources & secure file uploads")
public class ResourceController {
    private final ResourceService service;
    private final CurrentUserService currentUserService;

    @PostMapping("/upload-intents")
    public UploadIntentDto createUploadIntent(@Valid @RequestBody UploadIntentRequest request) {
        return service.createUploadIntent(currentUserService.requireCurrentUser(), request);
    }

    @PostMapping("/{resourceId}/complete")
    public ResourceDto complete(@PathVariable UUID resourceId,
                                                @RequestBody(required = false) @Valid CompleteUploadRequest request) {
        return service.completeUpload(currentUserService.requireCurrentUser(), resourceId, request);
    }

    @GetMapping("/{resourceId}")
    public ResourceDto get(@PathVariable UUID resourceId) {
        return service.get(currentUserService.requireCurrentUser(), resourceId);
    }

    @GetMapping("/{resourceId}/download")
    public DownloadDto download(@PathVariable UUID resourceId) {
        return service.download(currentUserService.requireCurrentUser(), resourceId);
    }
}
