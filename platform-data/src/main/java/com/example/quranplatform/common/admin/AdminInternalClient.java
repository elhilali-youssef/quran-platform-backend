package com.example.quranplatform.common.admin;

import com.example.quranplatform.admin.dto.AuditEventDto;
import com.example.quranplatform.admin.dto.AuditEventPage;
import com.example.quranplatform.admin.dto.OutboxEventDto;
import com.example.quranplatform.admin.dto.OutboxEventPage;
import com.example.quranplatform.admin.dto.OutboxSummary;
import com.example.quranplatform.admin.dto.RetryResult;
import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.client.InternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.outbox.OutboxStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Aggregates audit/outbox operations across service-owned databases using each service's internal API.
 * No service reads another service's tables; every response is merged and sorted by createdAt.
 */
@Component
public class AdminInternalClient {
    private static final Logger log = LoggerFactory.getLogger(AdminInternalClient.class);
    private final InternalClient http;
    private final AppProperties properties;

    public AdminInternalClient(InternalClient http, AppProperties properties) {
        this.http = http;
        this.properties = properties;
    }

    private List<String> baseUrls() {
        AppProperties.Clients c = properties.getClients();
        return List.of(c.getAccessUrl(), c.getQuranUrl(), c.getClassroomUrl(), c.getLearningUrl(),
                c.getNotificationUrl(), c.getReportingUrl(), c.getAdminUrl());
    }

    public Map<String, Long> outboxSummary() {
        Map<String, Long> total = new LinkedHashMap<>();
        for (OutboxStatus st : OutboxStatus.values()) total.put(st.name(), 0L);
        for (String base : baseUrls()) {
            try {
                OutboxSummary summary = http.get(base, "/internal/v1/outbox/summary", OutboxSummary.class);
                if (summary != null && summary.counts() != null) {
                    summary.counts().forEach((k, v) -> total.merge(k, v == null ? 0L : v, Long::sum));
                }
            } catch (ApiException e) {
                log.warn("Unable to read outbox summary from {}: {}", base, e.getMessage());
            }
        }
        return total;
    }

    public PageResponse<OutboxEventDto> outboxEvents(OutboxStatus status, String eventType, String aggregateType,
                                                      String aggregateId, int page, int size) {
        StringBuilder q = new StringBuilder("/internal/v1/outbox/events?page=0&size=").append(Math.max(1, page * size + size));
        if (status != null) q.append("&status=").append(enc(status.name()));
        if (eventType != null && !eventType.isBlank()) q.append("&eventType=").append(enc(eventType.trim()));
        if (aggregateType != null && !aggregateType.isBlank()) q.append("&aggregateType=").append(enc(aggregateType.trim()));
        if (aggregateId != null && !aggregateId.isBlank()) q.append("&aggregateId=").append(enc(aggregateId.trim()));
        List<OutboxEventDto> all = new ArrayList<>();
        long total = 0;
        for (String base : baseUrls()) {
            try {
                OutboxEventPage p = http.get(base, q.toString(), OutboxEventPage.class);
                if (p != null) {
                    if (p.content() != null) all.addAll(p.content());
                    total += p.totalElements();
                }
            } catch (ApiException e) {
                log.warn("Unable to read outbox events from {}: {}", base, e.getMessage());
            }
        }
        all.sort(Comparator.comparing(OutboxEventDto::createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        int offset = Math.max(0, page) * Math.max(1, size);
        List<OutboxEventDto> slice = offset >= all.size() ? List.of()
                : all.subList(offset, Math.min(all.size(), offset + Math.max(1, size)));
        return PageResponse.slice(slice, Math.max(0, page), Math.max(1, size), total);
    }

    public RetryResult retryOutboxEvent(UUID eventId, UUID actorId, String actorSubject) {
        for (String base : baseUrls()) {
            try {
                return http.post(base, "/internal/v1/outbox/events/" + eventId + "/retry?actorId=" + actorId
                                + "&actorSubject=" + enc(actorSubject == null ? "" : actorSubject),
                        Map.of(), RetryResult.class);
            } catch (ApiException e) {
                if (e.getStatus() == HttpStatus.NOT_FOUND) continue;
                throw e;
            }
        }
        throw ApiException.notFound("Outbox event");
    }

    public PageResponse<AuditEventDto> auditEvents(UUID actorId, String action, String targetType, String targetId,
                                                   Instant from, Instant to, int page, int size) {
        StringBuilder q = new StringBuilder("/internal/v1/audit-events?page=0&size=").append(Math.max(1, page * size + size));
        if (actorId != null) q.append("&actorId=").append(actorId);
        if (action != null && !action.isBlank()) q.append("&action=").append(enc(action.trim()));
        if (targetType != null && !targetType.isBlank()) q.append("&targetType=").append(enc(targetType.trim()));
        if (targetId != null && !targetId.isBlank()) q.append("&targetId=").append(enc(targetId.trim()));
        if (from != null) q.append("&from=").append(enc(from.toString()));
        if (to != null) q.append("&to=").append(enc(to.toString()));
        List<AuditEventDto> all = new ArrayList<>();
        long total = 0;
        for (String base : baseUrls()) {
            try {
                AuditEventPage p = http.get(base, q.toString(), AuditEventPage.class);
                if (p != null) {
                    if (p.content() != null) all.addAll(p.content());
                    total += p.totalElements();
                }
            } catch (ApiException e) {
                log.warn("Unable to read audit events from {}: {}", base, e.getMessage());
            }
        }
        all.sort(Comparator.comparing(AuditEventDto::createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        int offset = Math.max(0, page) * Math.max(1, size);
        List<AuditEventDto> slice = offset >= all.size() ? List.of()
                : all.subList(offset, Math.min(all.size(), offset + Math.max(1, size)));
        return PageResponse.slice(slice, Math.max(0, page), Math.max(1, size), total);
    }

    private String enc(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
