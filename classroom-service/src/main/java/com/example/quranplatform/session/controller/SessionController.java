package com.example.quranplatform.session.controller;

import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.session.dto.CancelRequest;
import com.example.quranplatform.session.dto.CreateSessionRequest;
import com.example.quranplatform.session.dto.PatchSessionRequest;
import com.example.quranplatform.session.dto.QuranRefDto;
import com.example.quranplatform.session.dto.SessionDto;
import com.example.quranplatform.session.dto.SessionHistoryDto;
import com.example.quranplatform.session.dto.SummaryDto;
import com.example.quranplatform.session.dto.SummaryRequest;
import com.example.quranplatform.session.dto.WorkspaceDto;
import com.example.quranplatform.session.entity.SessionStatus;
import com.example.quranplatform.session.service.SessionService;
import com.example.quranplatform.session.service.SessionWorkspaceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Sessions")
public class SessionController {
    private final SessionService service;
    private final SessionWorkspaceService workspaceService;
    private final CurrentUserService currentUserService;

    @GetMapping("/groups/{groupId}/sessions")
    public PageResponse<SessionDto> list(@PathVariable UUID groupId,
                                                        @RequestParam(required = false) Instant from,
                                                        @RequestParam(required = false) Instant to,
                                                        @RequestParam(required = false) SessionStatus status,
                                                        @ParameterObject @PageableDefault(size = 20, sort = "scheduledStartAt") Pageable pageable) {
        return PageResponse.of(service.listForGroup(currentUserService.requireCurrentUser(), groupId, from, to, status, pageable));
    }

    @PostMapping("/groups/{groupId}/sessions")
    public SessionDto create(@PathVariable UUID groupId, @Valid @RequestBody CreateSessionRequest request) {
        return service.createOneOff(currentUserService.requireCurrentUser(), groupId, request);
    }

    @GetMapping("/sessions/{sessionId}")
    public SessionDto get(@PathVariable UUID sessionId) {
        return service.get(currentUserService.requireCurrentUser(), sessionId);
    }

    @GetMapping("/sessions/{sessionId}/workspace")
    public WorkspaceDto workspace(@PathVariable UUID sessionId) {
        return workspaceService.get(currentUserService.requireCurrentUser(), sessionId);
    }

    @PatchMapping("/sessions/{sessionId}")
    public SessionDto patch(@PathVariable UUID sessionId, @Valid @RequestBody PatchSessionRequest request) {
        return service.patch(currentUserService.requireCurrentUser(), sessionId, request);
    }

    @PostMapping("/sessions/{sessionId}/publish")
    public SessionDto publish(@PathVariable UUID sessionId) {
        return service.publish(currentUserService.requireCurrentUser(), sessionId);
    }

    @PostMapping("/sessions/{sessionId}/start")
    public SessionDto start(@PathVariable UUID sessionId) {
        return service.startLive(currentUserService.requireCurrentUser(), sessionId);
    }

    @PostMapping("/sessions/{sessionId}/cancel")
    public SessionDto cancel(@PathVariable UUID sessionId, @RequestBody(required = false) @Valid CancelRequest request) {
        return service.cancel(currentUserService.requireCurrentUser(), sessionId, request);
    }

    @PostMapping("/sessions/{sessionId}/complete")
    public SessionDto complete(@PathVariable UUID sessionId, @RequestParam(required = false) String reason) {
        return service.complete(currentUserService.requireCurrentUser(), sessionId, reason);
    }

    @GetMapping("/sessions/{sessionId}/history")
    public List<SessionHistoryDto> history(@PathVariable UUID sessionId) {
        return service.history(currentUserService.requireCurrentUser(), sessionId);
    }

    @GetMapping("/sessions/{sessionId}/quran-references")
    public List<QuranRefDto> quranReferences(@PathVariable UUID sessionId) {
        return service.quranReferences(currentUserService.requireCurrentUser(), sessionId);
    }

    @GetMapping("/sessions/{sessionId}/summary")
    public SummaryDto summary(@PathVariable UUID sessionId) {
        return service.summary(currentUserService.requireCurrentUser(), sessionId);
    }

    @PutMapping("/sessions/{sessionId}/summary")
    public SummaryDto saveSummary(@PathVariable UUID sessionId, @Valid @RequestBody SummaryRequest request) {
        return service.upsertSummary(currentUserService.requireCurrentUser(), sessionId, request);
    }

    @PostMapping("/sessions/{sessionId}/summary/publish")
    public SummaryDto publishSummary(@PathVariable UUID sessionId) {
        return service.publishSummary(currentUserService.requireCurrentUser(), sessionId);
    }
}
