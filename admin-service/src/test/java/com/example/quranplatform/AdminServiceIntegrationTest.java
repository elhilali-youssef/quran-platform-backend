package com.example.quranplatform;

import com.example.quranplatform.admin.dto.AuditEventDto;
import com.example.quranplatform.admin.dto.OutboxEventDto;
import com.example.quranplatform.admin.dto.RetryResult;
import com.example.quranplatform.common.admin.AdminInternalClient;
import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.audit.AuditEventRepository;
import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.outbox.OutboxEvent;
import com.example.quranplatform.common.outbox.OutboxEventRepository;
import com.example.quranplatform.common.outbox.OutboxStatus;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = AdminServiceApplication.class, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.liquibase.enabled=true",
        "app.jobs.enabled=false",
        "app.quran.auto-import-free-warsh=false",
        "app.quran.auto-import-free-warsh-audio=false",
        "app.security.issuer-uri=http://localhost:1/realms/test",
        "app.storage.local-path=/tmp/opencode/test-storage-admin",
        "app.security.token-secret=test-secret"
})
@AutoConfigureMockMvc
@Transactional
class AdminServiceIntegrationTest {
    private static final String INTERNAL_KEY = "dev-internal-api-key-change-me";

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase::jdbcUrl);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> "http://localhost:1/realms/test");
    }

    @MockBean AdminInternalClient adminClient;
    @MockBean CurrentUserService currentUserService;

    @Autowired MockMvc mockMvc;
    @Autowired OutboxEventRepository outboxRepository;
    @Autowired AuditEventRepository auditRepository;
    @Autowired AuditService auditService;

    private SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor adminJwt() {
        return jwt().jwt(j -> j.subject("sub-admin").claim("email", "admin@test.local").claim("name", "Admin"))
                .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_PLATFORM_ADMIN"));
    }

    @Test
    void schemaValidatesAndLocalAuditAndOutboxInternalApisWork() throws Exception {
        mockMvc.perform(get("/internal/v1/outbox/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(get("/internal/v1/outbox/summary").header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counts.PENDING").isNumber())
                .andExpect(jsonPath("$.counts.FAILED").isNumber());

        OutboxEvent failed = new OutboxEvent();
        failed.setAggregateType("SESSION");
        failed.setAggregateId(UUID.randomUUID().toString());
        failed.setEventType("SESSION_PUBLISHED");
        failed.setPayloadJson("{\"sessionId\":\"" + UUID.randomUUID() + "\"}");
        failed.setIdempotencyKey("failed-event-" + UUID.randomUUID());
        failed.setStatus(OutboxStatus.FAILED);
        failed.setAttempts(7);
        failed.setAvailableAt(Instant.now());
        failed.setLastError("boom");
        failed = outboxRepository.save(failed);
        UUID eventId = failed.getId();

        auditService.record(UUID.randomUUID(), "sub-teacher", "GROUP_UPDATED", "GROUP", failed.getAggregateId(),
                Map.of("name", "old"), Map.of("name", "new"), "rename");

        mockMvc.perform(get("/internal/v1/outbox/events")
                        .param("status", "FAILED").param("eventType", "SESSION_PUBLISHED")
                        .header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(failed.getId().toString()))
                .andExpect(jsonPath("$.content[0].attempts").value(7));
        mockMvc.perform(get("/internal/v1/outbox/events").param("status", "BOGUS")
                        .header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCodes.VALIDATION_FAILED));

        mockMvc.perform(get("/internal/v1/audit-events").param("action", "GROUP_UPDATED")
                        .header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].actorSubject").value("sub-teacher"))
                .andExpect(jsonPath("$.content[0].reason").value("rename"));

        UUID actorId = UUID.randomUUID();
        mockMvc.perform(post("/internal/v1/outbox/events/{id}/retry", failed.getId())
                        .param("actorId", actorId.toString()).param("actorSubject", "sub-admin")
                        .header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(failed.getId().toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.attempts").value(0));
        OutboxEvent retried = outboxRepository.findById(failed.getId()).orElseThrow();
        assertThat(retried.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(retried.getAttempts()).isZero();
        assertThat(retried.getLastError()).isNull();
        assertThat(auditRepository.findAll()).anyMatch(a -> "OUTBOX_EVENT_RETRIED".equals(a.getAction())
                && actorId.equals(a.getActorId()) && eventId.toString().equals(a.getTargetId()));

        mockMvc.perform(post("/internal/v1/outbox/events/{id}/retry", failed.getId())
                        .header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCodes.INVALID_STATE));
        mockMvc.perform(post("/internal/v1/outbox/events/{id}/retry", UUID.randomUUID())
                        .header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminApiDelegatesToAggregationClientAndRequiresPlatformAdmin() throws Exception {
        UUID actorId = UUID.randomUUID();
        CurrentUser admin = new CurrentUser(actorId, "sub-admin", "admin@test.local", "Admin",
                Set.of("ROLE_PLATFORM_ADMIN"), true);
        when(currentUserService.requireCurrentUser()).thenReturn(admin);

        UUID auditId = UUID.randomUUID();
        AuditEventDto audit = new AuditEventDto(auditId, actorId, "sub-admin", "GROUP_CREATED", "GROUP",
                UUID.randomUUID().toString(), "{}", "{}", "init", "trace-1", "127.0.0.1", Instant.now());
        when(adminClient.auditEvents(eq(actorId), eq("GROUP_CREATED"), eq("GROUP"), isNull(), isNull(), isNull(),
                eq(1), eq(2))).thenReturn(new PageResponse<>(List.of(audit), 1, 2, 3, 2, false, true));

        mockMvc.perform(get("/api/v1/admin/audit-events")
                        .param("actorId", actorId.toString()).param("action", "GROUP_CREATED")
                        .param("targetType", "GROUP").param("page", "1").param("size", "2")
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(auditId.toString()))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/v1/admin/audit-events")
                        .param("from", "2026-01-02T00:00:00Z").param("to", "2026-01-01T00:00:00Z").with(adminJwt()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCodes.VALIDATION_FAILED));

        UUID eventId = UUID.randomUUID();
        String aggregateId = UUID.randomUUID().toString();
        OutboxEventDto event = new OutboxEventDto(eventId, "SESSION", aggregateId, "SESSION_PUBLISHED",
                "{}", "FAILED", 5, "key-1", Instant.now(), null, "boom", Instant.now(), Instant.now());
        when(adminClient.outboxEvents(eq(OutboxStatus.FAILED), eq("SESSION_PUBLISHED"), eq("SESSION"),
                eq(aggregateId), eq(0), eq(25)))
                .thenReturn(new PageResponse<>(List.of(event), 0, 25, 1, 1, true, true));
        mockMvc.perform(get("/api/v1/admin/outbox/events")
                        .param("status", "FAILED").param("eventType", "SESSION_PUBLISHED")
                        .param("aggregateType", "SESSION").param("aggregateId", aggregateId)
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("FAILED"))
                .andExpect(jsonPath("$.content[0].attempts").value(5));

        when(adminClient.outboxSummary()).thenReturn(Map.of("PENDING", 4L, "PROCESSED", 12L));
        mockMvc.perform(get("/api/v1/admin/outbox/summary").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.PENDING").value(4))
                .andExpect(jsonPath("$.PROCESSED").value(12));

        when(adminClient.retryOutboxEvent(eq(eventId), eq(actorId), eq("sub-admin")))
                .thenReturn(new RetryResult(eventId, "PENDING", 0, Instant.parse("2026-01-01T00:00:00Z")));
        mockMvc.perform(post("/api/v1/admin/outbox/events/{id}/retry", eventId).with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(eventId.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"));

        verify(adminClient).retryOutboxEvent(eventId, actorId, "sub-admin");

        // Non-admin users are blocked before any aggregation call is made.
        CurrentUser regular = new CurrentUser(UUID.randomUUID(), "sub-user", "user@test.local", "User", Set.of(), false);
        when(currentUserService.requireCurrentUser()).thenReturn(regular);
        mockMvc.perform(get("/api/v1/admin/outbox/summary").with(jwt().jwt(j -> j.subject("sub-user"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCodes.FORBIDDEN));
        mockMvc.perform(get("/api/v1/admin/audit-events").with(jwt().jwt(j -> j.subject("sub-user"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/outbox/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCodes.UNAUTHORIZED));
    }
    @Test
    void exposesOwnOpenApiSliceForAggregatedContract() throws Exception {
        String yaml = mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        java.nio.file.Path target = java.nio.file.Path.of("target", "openapi.yaml");
        java.nio.file.Files.createDirectories(target.getParent());
        java.nio.file.Files.writeString(target, yaml, java.nio.charset.StandardCharsets.UTF_8);
        org.assertj.core.api.Assertions.assertThat(yaml)
                .as("OpenAPI contract")
                .contains("openapi: 3.")
                .contains("bearerAuth")
                .doesNotContain("/internal/v1");
        for (String path : java.util.List.of(
                "/api/v1/admin/audit-events",
                "/api/v1/admin/outbox/events",
                "/api/v1/admin/outbox/summary",
                "/api/v1/admin/outbox/events/{eventId}/retry"
        )) {
            org.assertj.core.api.Assertions.assertThat(yaml).as("OpenAPI path " + path).contains(path + ":");
        }
    }

}
