package com.example.quranplatform.admin.service;

import com.example.quranplatform.admin.dto.AuditEventDto;
import com.example.quranplatform.admin.dto.OutboxEventDto;
import com.example.quranplatform.admin.dto.RetryResult;
import com.example.quranplatform.common.outbox.OutboxStatus;
import com.example.quranplatform.common.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public interface AdministrationService {
    Page<AuditEventDto> listAudit(CurrentUser actor, UUID actorId, String action, String targetType, String targetId, Instant from, Instant to, Pageable pageable);
    Page<OutboxEventDto> listOutbox(CurrentUser actor, OutboxStatus status, String eventType, String aggregateType, String aggregateId, Pageable pageable);
    Map<String, Long> outboxSummary(CurrentUser actor);
    RetryResult retryOutboxEvent(CurrentUser actor, UUID eventId);
}
