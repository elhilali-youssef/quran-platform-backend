package com.example.quranplatform.verse.controller;

import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.verse.dto.CreateVerseActivityRequest;
import com.example.quranplatform.verse.dto.PresentVerseActivityRequest;
import com.example.quranplatform.verse.dto.ReviewVerseActivityRequest;
import com.example.quranplatform.verse.dto.UpdateVerseActivityRequest;
import com.example.quranplatform.verse.dto.VerseActivityDto;
import com.example.quranplatform.verse.service.VerseActivityService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Verse activities")
public class VerseActivityController {
    private final VerseActivityService service;
    private final CurrentUserService currentUserService;

    @PostMapping("/sessions/{sessionId}/verse-activities")
    @ResponseStatus(HttpStatus.CREATED)
    public VerseActivityDto create(@PathVariable UUID sessionId,
                                                   @Valid @RequestBody CreateVerseActivityRequest request) {
        return service.create(currentUserService.requireCurrentUser(), sessionId, request);
    }

    @GetMapping("/sessions/{sessionId}/verse-activities")
    public List<VerseActivityDto> listForSession(@PathVariable UUID sessionId) {
        return service.listForSession(currentUserService.requireCurrentUser(), sessionId);
    }

    @GetMapping("/students/me/verse-activities")
    public List<VerseActivityDto> mine() {
        return service.listMine(currentUserService.requireCurrentUser());
    }

    @GetMapping("/verse-activities/{activityId}")
    public VerseActivityDto get(@PathVariable UUID activityId) {
        return service.get(currentUserService.requireCurrentUser(), activityId);
    }

    @PatchMapping("/verse-activities/{activityId}")
    public VerseActivityDto update(@PathVariable UUID activityId,
                                                   @Valid @RequestBody UpdateVerseActivityRequest request) {
        return service.update(currentUserService.requireCurrentUser(), activityId, request);
    }

    @PostMapping("/verse-activities/{activityId}/review")
    public VerseActivityDto review(@PathVariable UUID activityId,
                                                   @Valid @RequestBody ReviewVerseActivityRequest request) {
        return service.review(currentUserService.requireCurrentUser(), activityId, request);
    }

    @PostMapping("/verse-activities/{activityId}/mark-presented")
    public VerseActivityDto markPresented(@PathVariable UUID activityId,
                                                          @Valid @RequestBody(required = false) PresentVerseActivityRequest request) {
        return service.markPresented(currentUserService.requireCurrentUser(), activityId, request);
    }
}
