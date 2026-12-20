package com.example.quranplatform.admin.controller;

import com.example.quranplatform.admin.dto.AuditEventDto;
import com.example.quranplatform.admin.dto.OutboxEventDto;
import com.example.quranplatform.admin.dto.RetryResult;
import com.example.quranplatform.admin.service.AdministrationService;
import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.outbox.OutboxStatus;
import com.example.quranplatform.common.security.CurrentUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "Admin - Audit & outbox operations")
public class AdminOperationsController {
    private final AdministrationService service;
    private final CurrentUserService currentUserService;

    @GetMapping("/audit-events")
    public PageResponse<AuditEventDto> auditEvents(
            @RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) String targetId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @ParameterObject @PageableDefault(size = 25, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        if (from != null && to != null && to.isBefore(from)) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "to must not be before from.");
        }
        return PageResponse.of(service.listAudit(currentUserService.requireCurrentUser(), actorId, action, targetType, targetId, from, to, pageable));
    }

    @GetMapping("/outbox/events")
    public PageResponse<OutboxEventDto> outboxEvents(
            @RequestParam(required = false) OutboxStatus status,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String aggregateType,
            @RequestParam(required = false) String aggregateId,
            @ParameterObject @PageableDefault(size = 25, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(service.listOutbox(currentUserService.requireCurrentUser(), status, eventType, aggregateType, aggregateId, pageable));
    }

    @GetMapping("/outbox/summary")
    public Map<String, Long> outboxSummary() {
        return service.outboxSummary(currentUserService.requireCurrentUser());
    }

    @PostMapping("/outbox/events/{eventId}/retry")
    public RetryResult retryOutboxEvent(@PathVariable UUID eventId) {
        return service.retryOutboxEvent(currentUserService.requireCurrentUser(), eventId);
    }
}
