package com.example.quranplatform.admin.service.impl;

import com.example.quranplatform.admin.dto.AuditEventDto;
import com.example.quranplatform.admin.dto.OutboxEventDto;
import com.example.quranplatform.admin.dto.RetryResult;
import com.example.quranplatform.admin.service.AdministrationService;
import com.example.quranplatform.common.admin.AdminInternalClient;
import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.outbox.OutboxStatus;
import com.example.quranplatform.common.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Admin operations aggregated over service-owned internal audit/outbox APIs.
 * admin-service does not access other services' databases directly.
 */
@Service
@RequiredArgsConstructor
public class AdministrationServiceImpl implements AdministrationService {
    private final AdminInternalClient adminClient;

    public Page<AuditEventDto> listAudit(CurrentUser actor, UUID actorId, String action, String targetType, String targetId,
                                         Instant from, Instant to, Pageable pageable) {
        requireAdmin(actor);
        PageResponse<AuditEventDto> page = adminClient.auditEvents(actorId, action, targetType, targetId, from, to,
                pageable.getPageNumber(), pageable.getPageSize());
        return new PageImpl<>(page.content(), pageable, page.totalElements());
    }

    public Page<OutboxEventDto> listOutbox(CurrentUser actor, OutboxStatus status, String eventType, String aggregateType,
                                           String aggregateId, Pageable pageable) {
        requireAdmin(actor);
        PageResponse<OutboxEventDto> page = adminClient.outboxEvents(status, eventType, aggregateType, aggregateId,
                pageable.getPageNumber(), pageable.getPageSize());
        return new PageImpl<>(page.content(), pageable, page.totalElements());
    }

    public Map<String, Long> outboxSummary(CurrentUser actor) {
        requireAdmin(actor);
        return adminClient.outboxSummary();
    }

    public RetryResult retryOutboxEvent(CurrentUser actor, UUID eventId) {
        requireAdmin(actor);
        return adminClient.retryOutboxEvent(eventId, actor.id(), actor.keycloakSubject());
    }

    private void requireAdmin(CurrentUser actor) {
        if (actor == null || !actor.platformAdmin()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        }
    }
}
