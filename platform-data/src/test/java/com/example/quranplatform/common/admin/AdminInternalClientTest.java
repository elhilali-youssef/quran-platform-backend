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
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.outbox.OutboxStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminInternalClientTest {
    private InternalClient http;
    private AppProperties properties;
    private AdminInternalClient client;

    @BeforeEach
    void setUp() {
        http = mock(InternalClient.class);
        properties = new AppProperties();
        properties.getClients().setAccessUrl("http://access");
        properties.getClients().setQuranUrl("http://quran");
        properties.getClients().setClassroomUrl("http://classroom");
        properties.getClients().setLearningUrl("http://learning");
        properties.getClients().setNotificationUrl("http://notification");
        properties.getClients().setReportingUrl("http://reporting");
        properties.getClients().setAdminUrl("http://admin");
        client = new AdminInternalClient(http, properties);
    }

    @Test
    void outboxSummarySumsAllServicesAndIgnoresUnavailableOnes() {
        when(http.get("http://access", "/internal/v1/outbox/summary", OutboxSummary.class))
                .thenReturn(new OutboxSummary(Map.of("PENDING", 2L, "FAILED", 1L)));
        when(http.get("http://quran", "/internal/v1/outbox/summary", OutboxSummary.class))
                .thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.DEPENDENCY_UNAVAILABLE, "down"));
        when(http.get("http://classroom", "/internal/v1/outbox/summary", OutboxSummary.class))
                .thenReturn(new OutboxSummary(Map.of("PENDING", 3L, "PROCESSED", 7L)));
        for (String base : List.of("http://learning", "http://notification", "http://reporting", "http://admin")) {
            when(http.get(base, "/internal/v1/outbox/summary", OutboxSummary.class))
                    .thenReturn(new OutboxSummary(Map.of()));
        }

        Map<String, Long> summary = client.outboxSummary();

        assertThat(summary).containsKeys("PENDING", "PROCESSED", "FAILED");
        assertThat(summary.get("PENDING")).isEqualTo(5L);
        assertThat(summary.get("PROCESSED")).isEqualTo(7L);
        assertThat(summary.get("FAILED")).isEqualTo(1L);
    }

    @Test
    void outboxEventsMergeSortAndSliceAcrossServices() {
        OutboxEventDto oldEvent = new OutboxEventDto(UUID.randomUUID(), "SESSION", "1", "SESSION_CREATED",
                "{}", "PENDING", 0, "k1", Instant.now(), null, null,
                Instant.parse("2026-01-01T10:00:00Z"), Instant.parse("2026-01-01T10:00:00Z"));
        OutboxEventDto newest = new OutboxEventDto(UUID.randomUUID(), "ASSIGNMENT", "2", "ASSIGNMENT_CREATED",
                "{}", "PENDING", 0, "k2", Instant.now(), null, null,
                Instant.parse("2026-01-03T10:00:00Z"), Instant.parse("2026-01-03T10:00:00Z"));
        OutboxEventDto middle = new OutboxEventDto(UUID.randomUUID(), "GROUP", "3", "GROUP_CREATED",
                "{}", "FAILED", 5, "k3", Instant.now(), null, "boom",
                Instant.parse("2026-01-02T10:00:00Z"), Instant.parse("2026-01-02T10:00:00Z"));
        when(http.get(eq("http://access"), contains("/internal/v1/outbox/events?"), eq(OutboxEventPage.class)))
                .thenReturn(new OutboxEventPage(List.of(oldEvent, newest), 2));
        when(http.get(eq("http://quran"), contains("/internal/v1/outbox/events?"), eq(OutboxEventPage.class)))
                .thenReturn(new OutboxEventPage(List.of(middle), 1));
        for (String base : List.of("http://classroom", "http://learning", "http://notification", "http://reporting", "http://admin")) {
            when(http.get(eq(base), contains("/internal/v1/outbox/events?"), eq(OutboxEventPage.class)))
                    .thenReturn(new OutboxEventPage(List.of(), 0));
        }

        PageResponse<OutboxEventDto> page = client.outboxEvents(OutboxStatus.PENDING, "SESSION_CREATED", "SESSION",
                "agg-1", 1, 2);

        assertThat(page.totalElements()).isEqualTo(3L);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.first()).isFalse();
        assertThat(page.last()).isTrue();
        assertThat(page.content()).containsExactly(oldEvent);
        verify(http).get("http://access",
                "/internal/v1/outbox/events?page=0&size=4&status=PENDING&eventType=SESSION_CREATED&aggregateType=SESSION&aggregateId=agg-1",
                OutboxEventPage.class);
    }

    @Test
    void auditEventsMergeSortAndToleratePartialFailures() {
        UUID targetId = UUID.randomUUID();
        AuditEventDto first = new AuditEventDto(UUID.randomUUID(), UUID.randomUUID(), "sub-a", "GROUP_CREATED",
                "GROUP", targetId.toString(), "{}", "{}", null, "t1", "127.0.0.1", Instant.parse("2026-01-02T00:00:00Z"));
        AuditEventDto second = new AuditEventDto(UUID.randomUUID(), UUID.randomUUID(), "sub-b", "GROUP_UPDATED",
                "GROUP", targetId.toString(), "{}", "{}", "rename", "t2", "127.0.0.1", Instant.parse("2026-01-03T00:00:00Z"));
        when(http.get(eq("http://access"), startsWith("/internal/v1/audit-events?"), eq(AuditEventPage.class)))
                .thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.DEPENDENCY_UNAVAILABLE, "down"));
        when(http.get(eq("http://quran"), startsWith("/internal/v1/audit-events?"), eq(AuditEventPage.class)))
                .thenReturn(new AuditEventPage(List.of(first), 1));
        when(http.get(eq("http://classroom"), startsWith("/internal/v1/audit-events?"), eq(AuditEventPage.class)))
                .thenReturn(new AuditEventPage(List.of(second), 1));
        for (String base : List.of("http://learning", "http://notification", "http://reporting", "http://admin")) {
            when(http.get(eq(base), startsWith("/internal/v1/audit-events?"), eq(AuditEventPage.class)))
                    .thenReturn(new AuditEventPage(List.of(), 0));
        }

        PageResponse<AuditEventDto> page = client.auditEvents(targetId, "GROUP", "GROUP", "target-1",
                Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-05T00:00:00Z"), 0, 25);

        assertThat(page.totalElements()).isEqualTo(2L);
        assertThat(page.content()).containsExactly(second, first);
        verify(http).get("http://access",
                "/internal/v1/audit-events?page=0&size=25&actorId=" + targetId + "&action=GROUP&targetType=GROUP"
                        + "&targetId=target-1&from=2026-01-01T00%3A00%3A00Z&to=2026-01-05T00%3A00%3A00Z",
                AuditEventPage.class);
    }

    @Test
    void retryFindsOwningServiceByFallingThroughNotFoundAndPropagatesOtherErrors() {
        UUID eventId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        RetryResult result = new RetryResult(eventId, "PENDING", 0, Instant.now());
        ApiException notFound = ApiException.notFound("Outbox event");
        when(http.post(eq("http://access"), anyString(), eq(Map.of()), eq(RetryResult.class))).thenThrow(notFound);
        when(http.post(eq("http://quran"), startsWith("/internal/v1/outbox/events/" + eventId + "/retry"),
                eq(Map.of()), eq(RetryResult.class))).thenReturn(result);

        assertThat(client.retryOutboxEvent(eventId, actorId, "sub admin")).isEqualTo(result);
        verify(http, never()).post(eq("http://classroom"), anyString(), eq(Map.of()), eq(RetryResult.class));
        verify(http).post("http://quran",
                "/internal/v1/outbox/events/" + eventId + "/retry?actorId=" + actorId + "&actorSubject=sub+admin",
                Map.of(), RetryResult.class);

        when(http.post(eq("http://access"), anyString(), eq(Map.of()), eq(RetryResult.class)))
                .thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.DEPENDENCY_UNAVAILABLE, "down"));
        assertThatThrownBy(() -> client.retryOutboxEvent(eventId, actorId, "sub-admin"))
                .isInstanceOf(ApiException.class)
                .extracting("status").isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        for (String base : List.of("http://access", "http://quran", "http://classroom", "http://learning",
                "http://notification", "http://reporting", "http://admin")) {
            when(http.post(eq(base), anyString(), eq(Map.of()), eq(RetryResult.class))).thenThrow(notFound);
        }
        assertThatThrownBy(() -> client.retryOutboxEvent(eventId, actorId, "sub-admin"))
                .isInstanceOf(ApiException.class)
                .extracting("status").isEqualTo(HttpStatus.NOT_FOUND);
    }
}
