package com.example.quranplatform;

import com.example.quranplatform.access.client.AccessDtos;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.classroom.client.ClassroomDtos;
import com.example.quranplatform.classroom.client.ClassroomInternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.outbox.OutboxEvent;
import com.example.quranplatform.common.outbox.OutboxEventRepository;
import com.example.quranplatform.common.outbox.OutboxService;
import com.example.quranplatform.common.outbox.OutboxStatus;
import com.example.quranplatform.common.outbox.OutboxWorker;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.learning.client.LearningDtos;
import com.example.quranplatform.learning.client.LearningInternalClient;
import com.example.quranplatform.notification.dto.DeliveryAttemptDto;
import com.example.quranplatform.notification.dto.NotificationEventRequest;
import com.example.quranplatform.notification.dto.PreferenceInput;
import com.example.quranplatform.notification.dto.PreferencesUpdateRequest;
import com.example.quranplatform.notification.entity.NotificationChannel;
import com.example.quranplatform.notification.entity.NotificationDeliveryStatus;
import com.example.quranplatform.notification.entity.NotificationType;
import com.example.quranplatform.notification.repository.NotificationRepository;
import com.example.quranplatform.notification.service.NotificationService;
import com.example.quranplatform.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = NotificationServiceApplication.class, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.liquibase.enabled=true",
        "app.jobs.enabled=false",
        "app.quran.auto-import-free-warsh=false",
        "app.quran.auto-import-free-warsh-audio=false",
        "app.security.issuer-uri=http://localhost:1/realms/test",
        "app.storage.local-path=/tmp/opencode/test-storage-notification",
        "app.security.token-secret=test-secret"
})
@AutoConfigureMockMvc
@Transactional
class NotificationServiceIntegrationTest {
    private static final String INTERNAL_KEY = "dev-internal-api-key-change-me";

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase::jdbcUrl);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> "http://localhost:1/realms/test");
    }

    @MockBean AccessInternalClient access;
    @MockBean ClassroomInternalClient classroom;
    @MockBean LearningInternalClient learning;

    @Autowired MockMvc mockMvc;
    @Autowired NotificationService notificationService;
    @Autowired NotificationRepository notificationRepository;
    @Autowired OutboxService outboxService;
    @Autowired OutboxWorker outboxWorker;
    @Autowired OutboxEventRepository outboxEventRepository;
    @Autowired AppProperties properties;

    private CurrentUser principal(UUID userId, String label) {
        return new CurrentUser(userId, "sub-" + label, label + "@test.local", label, Set.of(), false);
    }

    private AccessDtos.UserContact contact(UUID userId, String label) {
        return new AccessDtos.UserContact(userId, label, label + "@test.local", "+212600000001", "ar", true);
    }

    @Test
    void liquibaseSchemaValidatesAndInternalApisRequireKey() throws Exception {
        mockMvc.perform(get("/internal/v1/stats/notifications"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(get("/internal/v1/stats/notifications").header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationsTotal").isNumber())
                .andExpect(jsonPath("$.deliveryAttemptsByStatus.SENT").isNumber());

        mockMvc.perform(post("/internal/v1/events")
                        .header("X-Internal-Api-Key", INTERNAL_KEY)
                        .contentType("application/json")
                        .content("{\"eventType\":\"MEMBERSHIP_CHANGED\",\"aggregateType\":\"MEMBERSHIP\",\"aggregateId\":\""
                                + UUID.randomUUID() + "\",\"payloadJson\":\"{\\\"userId\\\":\\\"" + UUID.randomUUID()
                                + "\\\"}\",\"idempotencyKey\":\"external-event-key\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(true));
    }

    @Test
    void notificationsAreIdempotentAndExternalFailuresSignalRetry() {
        UUID userId = UUID.randomUUID();
        CurrentUser userP = principal(userId, "notify");
        when(access.getContact(userId)).thenReturn(contact(userId, "Notify User"));

        boolean ok1 = notificationService.notifyUser(userId, NotificationType.CORRECTION_PUBLISHED,
                "تصحيح جديد", "نص", Map.of("k", "v"), "notify-test-1");
        boolean ok2 = notificationService.notifyUser(userId, NotificationType.CORRECTION_PUBLISHED,
                "تصحيح جديد", "نص", Map.of("k", "v"), "notify-test-1");
        assertThat(ok1).isTrue();
        assertThat(ok2).isTrue();
        String dedupeKey = "notify-test-1:" + userId;
        assertThat(notificationRepository.findByIdempotencyKey(dedupeKey)).isPresent();
        var inbox = notificationService.list(userP, false, PageRequest.of(0, 20));
        assertThat(inbox.page().getTotalElements()).isEqualTo(1);
        assertThat(inbox.unreadCount()).isEqualTo(1);

        var dto = inbox.page().getContent().get(0);
        notificationService.markRead(userP, dto.id());
        assertThat(notificationService.unreadCount(userP)).isZero();
        // Another user cannot mark this notification read.
        assertThatThrownBy(() -> notificationService.markRead(principal(UUID.randomUUID(), "other"), dto.id()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);

        // External channels require explicit consent before they can be enabled.
        assertThatThrownBy(() -> notificationService.putPreferences(userP, new PreferencesUpdateRequest(
                List.of(new PreferenceInput(NotificationType.SESSION_REMINDER,
                        NotificationChannel.EMAIL, true, false)))))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.VALIDATION_FAILED);

        notificationService.putPreferences(userP, new PreferencesUpdateRequest(
                List.of(new PreferenceInput(NotificationType.SESSION_REMINDER,
                        NotificationChannel.EMAIL, true, true))));
        assertThat(notificationService.getPreferences(userP)).anyMatch(p ->
                p.notificationType().equals("SESSION_REMINDER") && p.channel().equals("EMAIL")
                        && p.enabled() && p.consentGiven());

        // Email is disabled in test config -> adapter returns SKIPPED, no retry signal.
        boolean ok3 = notificationService.notifyUser(userId, NotificationType.SESSION_REMINDER,
                "تذكير", "نص", Map.of(), "notify-test-2");
        assertThat(ok3).isTrue();
        UUID nid = notificationRepository.findByIdempotencyKey("notify-test-2:" + userId).orElseThrow().getId();
        var attempts = notificationService.deliveryAttempts(nid);
        assertThat(attempts).hasSize(1);
        assertThat(attempts.get(0).status()).isEqualTo(NotificationDeliveryStatus.SKIPPED.name());

        // WhatsApp enabled without provider credentials returns a retryable failure; each retry records an attempt.
        boolean previouslyEnabled = properties.getIntegrations().isWhatsappEnabled();
        properties.getIntegrations().setWhatsappEnabled(true);
        try {
            notificationService.putPreferences(userP, new PreferencesUpdateRequest(
                    List.of(new PreferenceInput(NotificationType.SESSION_CANCELLED,
                            NotificationChannel.WHATSAPP, true, true))));
            boolean first = notificationService.notifyUser(userId, NotificationType.SESSION_CANCELLED,
                    "إلغاء", "نص", Map.of(), "notify-test-3");
            assertThat(first).isFalse();
            boolean second = notificationService.notifyUser(userId, NotificationType.SESSION_CANCELLED,
                    "إلغاء", "نص", Map.of(), "notify-test-3");
            assertThat(second).isFalse();
            UUID wid = notificationRepository.findByIdempotencyKey("notify-test-3:" + userId).orElseThrow().getId();
            var waAttempts = notificationService.deliveryAttempts(wid);
            assertThat(waAttempts).hasSize(2);
            assertThat(waAttempts).allMatch(a -> a.status().equals(NotificationDeliveryStatus.FAILED.name()));
            assertThat(waAttempts).extracting(DeliveryAttemptDto::attemptNumber).containsExactly(1, 2);
            // Still exactly one notification row (idempotent).
            assertThat(notificationRepository.findByIdempotencyKey("notify-test-3:" + userId)).isPresent();
        } finally {
            properties.getIntegrations().setWhatsappEnabled(previouslyEnabled);
        }
    }

    @Test
    void outboxHandlerRetriesTransientFailuresWithoutDuplicatingUserVisibleNotifications() {
        UUID groupId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID responsibleId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        CurrentUser studentP = principal(studentId, "student");
        CurrentUser responsibleP = principal(responsibleId, "responsible");

        lenient().when(access.getContact(studentId)).thenReturn(contact(studentId, "Student"));
        lenient().when(access.getContact(responsibleId)).thenReturn(contact(responsibleId, "Responsible"));
        lenient().when(access.activeStudentIds(any(), any())).thenReturn(List.of(studentId));
        lenient().when(access.activeResponsibleIds(any(), any())).thenReturn(List.of(responsibleId));
        Instant start = Instant.now().plusSeconds(3600);
        ClassroomDtos.SessionInternal session = new ClassroomDtos.SessionInternal(sessionId, groupId, null,
                start, start.plusSeconds(3600), "UTC", "جلسة اختبار", null, null, null, "PUBLISHED",
                null, null, null, UUID.randomUUID(), false, null, null, null, null, null, false);
        when(classroom.requireSession(sessionId)).thenReturn(session);

        notificationService.putPreferences(studentP, new PreferencesUpdateRequest(
                List.of(new PreferenceInput(NotificationType.SESSION_PUBLISHED,
                        NotificationChannel.WHATSAPP, true, true))));

        boolean previouslyEnabled = properties.getIntegrations().isWhatsappEnabled();
        properties.getIntegrations().setWhatsappEnabled(true);
        try {
            String eventKey = "session-published-outbox-test-" + UUID.randomUUID();
            UUID eventId = outboxService.record("SESSION", sessionId.toString(), "SESSION_PUBLISHED",
                    Map.of("sessionId", sessionId.toString(), "groupId", groupId.toString()), eventKey);
            // Duplicate record with same idempotency key is ignored.
            UUID duplicate = outboxService.record("SESSION", sessionId.toString(), "SESSION_PUBLISHED",
                    Map.of("sessionId", sessionId.toString(), "groupId", groupId.toString()), eventKey);
            assertThat(duplicate).isEqualTo(eventId);

            outboxWorker.process();
            OutboxEvent failed = outboxEventRepository.findById(eventId).orElseThrow();
            assertThat(failed.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(failed.getAttempts()).isEqualTo(1);
            assertThat(failed.getAvailableAt()).isAfter(Instant.now());

            // Both recipients received one notification; the student's WhatsApp attempt failed and is retryable.
            var studentInbox = notificationService.list(studentP, false, PageRequest.of(0, 20));
            assertThat(studentInbox.page().getTotalElements()).isEqualTo(1);
            var respInbox = notificationService.list(responsibleP, false, PageRequest.of(0, 20));
            assertThat(respInbox.page().getTotalElements()).isEqualTo(1);
            var studentNotificationId = studentInbox.page().getContent().get(0).id();
            assertThat(notificationService.deliveryAttempts(studentNotificationId))
                    .extracting(DeliveryAttemptDto::status)
                    .containsExactly(NotificationDeliveryStatus.FAILED.name());

            // Second attempt (after backoff) records another failed attempt but still a single notification row.
            failed.setAvailableAt(Instant.now().minusSeconds(1));
            outboxEventRepository.save(failed);
            outboxWorker.process();
            OutboxEvent retrying = outboxEventRepository.findById(eventId).orElseThrow();
            assertThat(retrying.getAttempts()).isEqualTo(2);
            assertThat(notificationService.list(studentP, false, PageRequest.of(0, 20)).page().getTotalElements()).isEqualTo(1);
            assertThat(notificationService.deliveryAttempts(studentNotificationId)).hasSize(2);

            // Once WhatsApp is disabled the adapter records SKIPPED (not retryable), so the event is processed.
            properties.getIntegrations().setWhatsappEnabled(false);
            retrying.setAvailableAt(Instant.now().minusSeconds(1));
            outboxEventRepository.save(retrying);
            outboxWorker.process();
            OutboxEvent processed = outboxEventRepository.findById(eventId).orElseThrow();
            assertThat(processed.getStatus()).isEqualTo(OutboxStatus.PROCESSED);
            assertThat(processed.getProcessedAt()).isNotNull();
            assertThat(notificationService.list(studentP, false, PageRequest.of(0, 20)).page().getTotalElements()).isEqualTo(1);
            assertThat(notificationService.deliveryAttempts(studentNotificationId))
                    .extracting(DeliveryAttemptDto::status)
                    .containsExactly(NotificationDeliveryStatus.FAILED.name(), NotificationDeliveryStatus.FAILED.name(),
                            NotificationDeliveryStatus.SKIPPED.name());
        } finally {
            properties.getIntegrations().setWhatsappEnabled(previouslyEnabled);
        }
    }

    @Test
    void reminderJobQueuesDueSessionAssignmentAndVerseDeadlineEventsIdempotently() {
        UUID groupId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID assignmentId = UUID.randomUUID();
        Instant soon = Instant.now().plusSeconds(600);
        ClassroomDtos.SessionInternal dueSession = new ClassroomDtos.SessionInternal(sessionId, groupId, null,
                soon, soon.plusSeconds(3600), "UTC", "جلسة قريبة", null, null, null, "PUBLISHED",
                null, null, null, UUID.randomUUID(), true, soon.plusSeconds(120), null, null, null, null, false);
        when(classroom.dueReminders(any(), any())).thenReturn(List.of(dueSession));
        when(classroom.dueVerseDeadlines(any(), any())).thenReturn(List.of(dueSession));
        when(learning.dueAssignments(any(), any())).thenReturn(List.of(new LearningDtos.AssignmentInternal(
                assignmentId, groupId, sessionId, "واجب", "TEXT", "PUBLISHED", soon, false, 1,
                null, null, null, null, null, null, null)));

        com.example.quranplatform.notification.service.NotificationReminderJob job = new com.example.quranplatform.notification.service.NotificationReminderJob(
                classroom, learning, outboxService, properties);
        int created = job.dispatchDueReminders();
        assertThat(created).isEqualTo(3);
        int matchedOnRerun = job.dispatchDueReminders();
        assertThat(matchedOnRerun).isEqualTo(3);
        assertThat(outboxEventRepository.findAll()).extracting("eventType")
                .contains("SESSION_REMINDER", "ASSIGNMENT_DUE_REMINDER", "VERSE_ACTIVITY_DEADLINE");
        assertThat(outboxEventRepository.findAll().stream()
                .filter(e -> Set.of("SESSION_REMINDER", "ASSIGNMENT_DUE_REMINDER", "VERSE_ACTIVITY_DEADLINE").contains(e.getEventType()))
                .count()).isEqualTo(3);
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
                "/api/v1/notifications",
                "/api/v1/notifications/unread-count",
                "/api/v1/notifications/{notificationId}/read",
                "/api/v1/notifications/read-all",
                "/api/v1/users/me/notification-preferences"
        )) {
            org.assertj.core.api.Assertions.assertThat(yaml).as("OpenAPI path " + path).contains(path + ":");
        }
    }

}
