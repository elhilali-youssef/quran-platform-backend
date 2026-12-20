package com.example.quranplatform.common.admin;

import io.swagger.v3.oas.annotations.Hidden;
import com.example.quranplatform.admin.dto.AuditEventDto;
import com.example.quranplatform.admin.dto.AuditEventPage;
import com.example.quranplatform.admin.dto.OutboxEventDto;
import com.example.quranplatform.admin.dto.OutboxEventPage;
import com.example.quranplatform.admin.dto.OutboxSummary;
import com.example.quranplatform.admin.dto.RetryResult;
import com.example.quranplatform.common.audit.AuditEvent;
import com.example.quranplatform.common.audit.AuditEventRepository;
import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.outbox.OutboxEvent;
import com.example.quranplatform.common.outbox.OutboxEventRepository;
import com.example.quranplatform.common.outbox.OutboxStatus;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Local audit/outbox read and retry endpoints exposed by every service that owns an audit/outbox schema.
 * admin-service aggregates these over internal HTTP calls; nothing is queried across databases.
 */
@Hidden
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class AuditOutboxInternalController {
    private final AuditEventRepository auditRepository;
    private final OutboxEventRepository outboxRepository;
    private final AuditService auditService;

    @GetMapping("/outbox/summary")
    public OutboxSummary outboxSummary() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (OutboxStatus st : OutboxStatus.values()) counts.put(st.name(), outboxRepository.countByStatus(st));
        return new OutboxSummary(counts);
    }

    @GetMapping("/outbox/events")
    public OutboxEventPage outboxEvents(@RequestParam(required = false) String status,
                                        @RequestParam(required = false) String eventType,
                                        @RequestParam(required = false) String aggregateType,
                                        @RequestParam(required = false) String aggregateId,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "25") int size) {
        OutboxStatus statusEnum = null;
        if (status != null && !status.isBlank()) {
            try { statusEnum = OutboxStatus.valueOf(status); }
            catch (IllegalArgumentException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Unknown outbox status."); }
        }
        final OutboxStatus filterStatus = statusEnum;
        Specification<OutboxEvent> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filterStatus != null) predicates.add(cb.equal(root.get("status"), filterStatus));
            if (eventType != null && !eventType.isBlank()) predicates.add(cb.equal(root.get("eventType"), eventType.trim()));
            if (aggregateType != null && !aggregateType.isBlank()) predicates.add(cb.equal(root.get("aggregateType"), aggregateType.trim()));
            if (aggregateId != null && !aggregateId.isBlank()) predicates.add(cb.equal(root.get("aggregateId"), aggregateId.trim()));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<OutboxEvent> result = outboxRepository.findAll(spec,
                PageRequest.of(Math.max(0, page), Math.max(1, size), Sort.by(Sort.Direction.DESC, "createdAt")));
        return new OutboxEventPage(result.getContent().stream().map(this::toOutboxDto).toList(), result.getTotalElements());
    }

    @PostMapping("/outbox/events/{eventId}/retry")
    public RetryResult retryOutboxEvent(@PathVariable UUID eventId,
                                        @RequestParam(required = false) UUID actorId,
                                        @RequestParam(required = false) String actorSubject) {
        OutboxEvent event = outboxRepository.findById(eventId).orElseThrow(() -> ApiException.notFound("Outbox event"));
        if (event.getStatus() != OutboxStatus.FAILED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE,
                    "Only permanently failed outbox events can be retried. Current status: " + event.getStatus() + ".");
        }
        String before = event.getStatus().name();
        event.setStatus(OutboxStatus.PENDING);
        event.setAttempts(0);
        event.setAvailableAt(Instant.now());
        event.setProcessedAt(null);
        event.setLastError(null);
        event = outboxRepository.save(event);
        auditService.record(actorId, actorSubject, "OUTBOX_EVENT_RETRIED", "OUTBOX_EVENT", eventId.toString(),
                Map.of("status", before), Map.of("status", event.getStatus().name(), "attempts", 0), null);
        return new RetryResult(event.getId(), event.getStatus().name(), event.getAttempts(), event.getAvailableAt());
    }

    @GetMapping("/audit-events")
    public AuditEventPage auditEvents(@RequestParam(required = false) UUID actorId,
                                      @RequestParam(required = false) String action,
                                      @RequestParam(required = false) String targetType,
                                      @RequestParam(required = false) String targetId,
                                      @RequestParam(required = false) Instant from,
                                      @RequestParam(required = false) Instant to,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "25") int size) {
        Specification<AuditEvent> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (actorId != null) predicates.add(cb.equal(root.get("actorId"), actorId));
            if (action != null && !action.isBlank()) predicates.add(cb.equal(root.get("action"), action.trim()));
            if (targetType != null && !targetType.isBlank()) predicates.add(cb.equal(root.get("targetType"), targetType.trim()));
            if (targetId != null && !targetId.isBlank()) predicates.add(cb.equal(root.get("targetId"), targetId.trim()));
            if (from != null) predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            if (to != null) predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<AuditEvent> result = auditRepository.findAll(spec,
                PageRequest.of(Math.max(0, page), Math.max(1, size), Sort.by(Sort.Direction.DESC, "createdAt")));
        return new AuditEventPage(result.getContent().stream().map(this::toAuditDto).toList(), result.getTotalElements());
    }

    private AuditEventDto toAuditDto(AuditEvent e) {
        return new AuditEventDto(e.getId(), e.getActorId(), e.getActorSubject(), e.getAction(), e.getTargetType(),
                e.getTargetId(), e.getBeforeJson(), e.getAfterJson(), e.getReason(), e.getCorrelationId(),
                e.getIpAddress(), e.getCreatedAt());
    }

    private OutboxEventDto toOutboxDto(OutboxEvent e) {
        return new OutboxEventDto(e.getId(), e.getAggregateType(), e.getAggregateId(), e.getEventType(),
                e.getPayloadJson(), e.getStatus().name(), e.getAttempts(), e.getIdempotencyKey(), e.getAvailableAt(),
                e.getProcessedAt(), e.getLastError(), e.getCreatedAt(), e.getUpdatedAt());
    }
}
