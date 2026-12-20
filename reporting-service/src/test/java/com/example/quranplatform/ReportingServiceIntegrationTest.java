package com.example.quranplatform;

import com.example.quranplatform.access.client.AccessDtos;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.assignment.dto.AssignmentDto;
import com.example.quranplatform.assignment.dto.StudentAssignmentDto;
import com.example.quranplatform.assignment.dto.SubmissionDto;
import com.example.quranplatform.attendance.dto.GroupAttendanceDto;
import com.example.quranplatform.classroom.client.ClassroomDtos;
import com.example.quranplatform.classroom.client.ClassroomInternalClient;
import com.example.quranplatform.common.admin.AdminInternalClient;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.group.dto.GroupInfo;
import com.example.quranplatform.group.entity.GroupStatus;
import com.example.quranplatform.learning.client.LearningDtos;
import com.example.quranplatform.learning.client.LearningInternalClient;
import com.example.quranplatform.notification.client.NotificationDtos;
import com.example.quranplatform.notification.client.NotificationInternalClient;
import com.example.quranplatform.quran.client.QuranDtos;
import com.example.quranplatform.quran.client.QuranInternalClient;
import com.example.quranplatform.reporting.service.ReportingService;
import com.example.quranplatform.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = ReportingServiceApplication.class, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.liquibase.enabled=true",
        "app.jobs.enabled=false",
        "app.quran.auto-import-free-warsh=false",
        "app.quran.auto-import-free-warsh-audio=false",
        "app.security.issuer-uri=http://localhost:1/realms/test",
        "app.storage.local-path=/tmp/opencode/test-storage-reporting",
        "app.security.token-secret=test-secret"
})
@AutoConfigureMockMvc
class ReportingServiceIntegrationTest {
    private static final String INTERNAL_KEY = "dev-internal-api-key-change-me";

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase::jdbcUrl);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> "http://localhost:1/realms/test");
    }

    @MockBean ClassroomInternalClient classroom;
    @MockBean LearningInternalClient learning;
    @MockBean AccessInternalClient access;
    @MockBean QuranInternalClient quran;
    @MockBean NotificationInternalClient notifications;
    @MockBean AdminInternalClient adminInternalClient;
    @MockBean CurrentUserService currentUserService;

    @Autowired MockMvc mockMvc;
    @Autowired ReportingService reportingService;

    private UUID groupId;
    private UUID actorId;
    private CurrentUser actor;
    private GroupInfo group;

    @BeforeEach
    void setUp() {
        groupId = UUID.randomUUID();
        actorId = UUID.randomUUID();
        actor = new CurrentUser(actorId, "sub-report", "report@test.local", "Report User", Set.of(), false);
        group = new GroupInfo(groupId, "Report Group", "Africa/Casablanca", GroupStatus.ACTIVE);
        lenient().when(currentUserService.requireCurrentUser()).thenReturn(actor);
        lenient().when(access.findInfo(groupId)).thenReturn(group);
        lenient().when(access.activeStudentIds(eq(groupId), any(LocalDate.class))).thenReturn(List.of(UUID.randomUUID(), UUID.randomUUID()));
        lenient().when(classroom.followupsByGroups(anyList())).thenReturn(List.of());
        lenient().when(classroom.exportsByGroups(anyList())).thenReturn(List.of());
        lenient().when(classroom.upcomingForGroups(anyList(), any(Integer.class))).thenReturn(List.of());
        lenient().when(learning.pendingSubmissions(anyList())).thenReturn(List.of());
        lenient().when(learning.correctionsByGroups(anyList(), anyList())).thenReturn(List.of());
        lenient().when(quran.latestReadingPosition(any())).thenReturn(null);
    }

    private ClassroomDtos.SessionInternal session(UUID id, String status, Instant start, Instant finalizedAt) {
        return new ClassroomDtos.SessionInternal(id, groupId, null, start, start.plusSeconds(3600),
                "Africa/Casablanca", "جلسة مراجعة", null, null, null, status, start.minusSeconds(3600),
                null, null, actorId, true, start.minusSeconds(7200), finalizedAt, finalizedAt == null ? null : actorId,
                start.minusSeconds(86400), start.minusSeconds(86400), true);
    }

    private LearningDtos.CorrectionInternal correction(UUID id, UUID studentId, String status, Instant createdAt) {
        return new LearningDtos.CorrectionInternal(id, UUID.randomUUID(), groupId, studentId, UUID.randomUUID(),
                UUID.randomUUID(), 1, 2, null, status, "ملاحظة", createdAt, createdAt.plusSeconds(60),
                "RESOLVED".equals(status) ? createdAt.plusSeconds(120) : null, null);
    }

    private StudentAssignmentDto studentAssignment(boolean overdue, String submissionStatus) {
        UUID assignmentId = UUID.randomUUID();
        AssignmentDto assignment = new AssignmentDto(assignmentId, groupId, null, null, null, null, null, null,
                null, null, "واجب التلاوة", null, "TEXT", Instant.now().minusSeconds(3600), true, "PUBLISHED",
                UUID.randomUUID(), 2, Instant.now().minusSeconds(86400), Instant.now().minusSeconds(86400));
        SubmissionDto submission = submissionStatus == null ? null
                : new SubmissionDto(UUID.randomUUID(), assignmentId, groupId, actorId, 1, true, submissionStatus,
                "نص", null, null, null, null, false, null, null, false, Instant.now().minusSeconds(3600),
                null, null, null, null, List.of());
        return new StudentAssignmentDto(assignment, submission, submission == null ? 0 : 1, 2, true, overdue);
    }

    @Test
    void schemaValidatesAndInternalOutboxEndpointsRequireKey() throws Exception {
        mockMvc.perform(get("/internal/v1/outbox/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(get("/internal/v1/outbox/summary").header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counts.PENDING").value(0));
        mockMvc.perform(get("/api/v1/reports/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void studentAndTeacherReportsAggregateServiceOwnedFigures() throws Exception {
        UUID studentId = actorId;
        Instant now = Instant.now();
        when(learning.correctionsByStudent(studentId)).thenReturn(List.of(
                correction(UUID.randomUUID(), studentId, "DRAFT", now.minusSeconds(500)),
                correction(UUID.randomUUID(), studentId, "OPEN", now.minusSeconds(400)),
                correction(UUID.randomUUID(), studentId, "PRACTICED", now.minusSeconds(300)),
                correction(UUID.randomUUID(), studentId, "RESOLVED", now.minusSeconds(200))));
        when(learning.listForMe(actor)).thenReturn(List.of(
                studentAssignment(true, null),
                studentAssignment(false, "REVIEWED"),
                studentAssignment(false, "CHANGES_REQUESTED")));
        when(quran.latestReadingPosition(studentId)).thenReturn(
                new QuranDtos.ReadingPositionSummary(UUID.randomUUID(), 2, 255, 42, now));
        when(classroom.upcomingFor(actor, 5)).thenReturn(List.of(
                session(UUID.randomUUID(), "PUBLISHED", now.plusSeconds(3600), null)));
        mockMvc.perform(get("/api/v1/reports/me").with(jwt().jwt(j -> j.subject("sub-report"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openCorrectionsCount").value(1))
                .andExpect(jsonPath("$.practicedCorrectionsCount").value(1))
                .andExpect(jsonPath("$.resolvedCorrectionsCount").value(1))
                .andExpect(jsonPath("$.recentCorrections.length()").value(3))
                .andExpect(jsonPath("$.assignmentStats.total").value(3))
                .andExpect(jsonPath("$.assignmentStats.notSubmitted").value(1))
                .andExpect(jsonPath("$.assignmentStats.changesRequested").value(1))
                .andExpect(jsonPath("$.assignmentStats.reviewed").value(1))
                .andExpect(jsonPath("$.assignmentStats.overdue").value(1))
                .andExpect(jsonPath("$.pendingAssignments.length()").value(2))
                .andExpect(jsonPath("$.lastReadingPosition.surahNumber").value(2))
                .andExpect(jsonPath("$.upcomingSessions.length()").value(1));

        when(access.accessibleGroupIds(eq(actor), any(LocalDate.class))).thenReturn(List.of(groupId));
        when(access.canTeachGroup(actor, groupId)).thenReturn(true);
        when(learning.correctionsByGroups(eq(List.of(groupId)), eq(List.of("OPEN", "PRACTICED")))).thenReturn(List.of(
                correction(UUID.randomUUID(), UUID.randomUUID(), "OPEN", now.minusSeconds(100)),
                correction(UUID.randomUUID(), UUID.randomUUID(), "PRACTICED", now.minusSeconds(50))));
        when(learning.pendingSubmissions(List.of(groupId))).thenReturn(List.of(
                new LearningDtos.PendingSubmissionInternal(UUID.randomUUID(), UUID.randomUUID(), "واجب",
                        groupId, UUID.randomUUID(), 1, "SUBMITTED", false, now.minusSeconds(30))));
        when(classroom.sessionsInRange(eq(List.of(groupId)), any(), any())).thenReturn(List.of(
                session(UUID.randomUUID(), "PUBLISHED", now.plusSeconds(7200), null),
                session(UUID.randomUUID(), "CANCELLED", now.plusSeconds(14400), null)));
        when(classroom.followupsByGroups(List.of(groupId))).thenReturn(List.of(
                new ClassroomDtos.FollowupInternal(UUID.randomUUID(), groupId, UUID.randomUUID(), "CONSECUTIVE",
                        "OPEN", 3, 3, now.minusSeconds(100), null, null),
                new ClassroomDtos.FollowupInternal(UUID.randomUUID(), groupId, UUID.randomUUID(), "CONSECUTIVE",
                        "RESOLVED", 3, 3, now.minusSeconds(200), actorId, now.minusSeconds(150))));
        when(classroom.upcomingForGroups(List.of(groupId), 20)).thenReturn(List.of(
                session(UUID.randomUUID(), "PUBLISHED", now.plusSeconds(3600), null)));

        mockMvc.perform(get("/api/v1/reports/teacher").with(jwt().jwt(j -> j.subject("sub-report"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groups.length()").value(1))
                .andExpect(jsonPath("$.groups[0].activeStudents").value(2))
                .andExpect(jsonPath("$.groups[0].upcomingSessionsNext7Days").value(1))
                .andExpect(jsonPath("$.groups[0].pendingCorrections").value(2))
                .andExpect(jsonPath("$.groups[0].pendingAssignmentReviews").value(1))
                .andExpect(jsonPath("$.groups[0].openAbsenceFollowups").value(1))
                .andExpect(jsonPath("$.pendingCorrectionsCount").value(2))
                .andExpect(jsonPath("$.pendingAssignmentReviews").value(1))
                .andExpect(jsonPath("$.upcomingSessions.length()").value(1))
                .andExpect(jsonPath("$.assignmentReviewQueue.length()").value(1));

        // Explicit group filter requires teaching access.
        when(access.canTeachGroup(actor, groupId)).thenReturn(false);
        mockMvc.perform(get("/api/v1/reports/teacher").param("groupId", groupId.toString())
                        .with(jwt().jwt(j -> j.subject("sub-report"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("GROUP_ACCESS_DENIED"));
        when(access.findInfo(UUID.randomUUID())).thenReturn(null);
        assertThatThrownBy(() -> reportingService.teacherReport(actor, UUID.randomUUID()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(org.springframework.http.HttpStatus.NOT_FOUND);
    }

    @Test
    void responsibleReportSummarizesFinalizationFollowupsAndAttendanceTrends() throws Exception {
        Instant now = Instant.now();
        when(access.accessibleGroupIds(eq(actor), any(LocalDate.class))).thenReturn(List.of(groupId));
        when(access.canCoordinateGroup(actor, groupId)).thenReturn(true);
        when(classroom.sessionsInRange(eq(List.of(groupId)), any(), any())).thenAnswer(inv -> {
            Instant from = inv.getArgument(1);
            if (from.isBefore(now.minusSeconds(3600))) {
                return List.of(
                        session(UUID.randomUUID(), "COMPLETED", now.minusSeconds(3600), now.minusSeconds(1200)),
                        session(UUID.randomUUID(), "COMPLETED", now.minusSeconds(7200), null));
            }
            return List.of(session(UUID.randomUUID(), "PUBLISHED", now.plusSeconds(3600), null));
        });
        UUID followupId = UUID.randomUUID();
        when(classroom.followupsByGroups(List.of(groupId))).thenReturn(List.of(
                new ClassroomDtos.FollowupInternal(followupId, groupId, UUID.randomUUID(), "CONSECUTIVE",
                        "OPEN", 3, 3, now.minusSeconds(2400), null, null),
                new ClassroomDtos.FollowupInternal(UUID.randomUUID(), groupId, UUID.randomUUID(), "ROLLING",
                        "ACKNOWLEDGED", 2, 5, now.minusSeconds(2000), actorId, now.minusSeconds(1000)),
                new ClassroomDtos.FollowupInternal(UUID.randomUUID(), groupId, UUID.randomUUID(), "CONSECUTIVE",
                        "RESOLVED", 3, 3, now.minusSeconds(9600), actorId, now.minusSeconds(9000))));
        when(classroom.attendanceStatusCounts(eq(List.of(groupId)), any(), any()))
                .thenReturn(Map.of("PRESENT", 10, "ABSENT", 3));
        when(classroom.exportsByGroups(List.of(groupId))).thenReturn(List.of(
                new ClassroomDtos.ExportInternal(UUID.randomUUID(), UUID.randomUUID(), groupId, "PNG", "READY",
                        2048L, actorId, now.minusSeconds(1800))));
        when(classroom.upcomingForGroups(List.of(groupId), 20)).thenReturn(List.of(
                session(UUID.randomUUID(), "PUBLISHED", now.plusSeconds(3600), null)));

        mockMvc.perform(get("/api/v1/reports/responsible").with(jwt().jwt(j -> j.subject("sub-report"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groups.length()").value(1))
                .andExpect(jsonPath("$.groups[0].upcomingSessionsNext7Days").value(1))
                .andExpect(jsonPath("$.groups[0].unfinalizedPastSessionsLast14Days").value(1))
                .andExpect(jsonPath("$.groups[0].openAbsenceFollowups").value(2))
                .andExpect(jsonPath("$.attendanceCompletion.recentSessionsCount").value(2))
                .andExpect(jsonPath("$.attendanceCompletion.finalizedRecentCount").value(1))
                .andExpect(jsonPath("$.attendanceCompletion.pendingFinalizationCount").value(1))
                .andExpect(jsonPath("$.attendanceCompletion.pendingFinalization.length()").value(1))
                .andExpect(jsonPath("$.absenceTrends.windowDays").value(30))
                .andExpect(jsonPath("$.absenceTrends.attendanceStatusCounts.ABSENT").value(3))
                .andExpect(jsonPath("$.absenceTrends.followupsCreatedInWindow").value(3))
                .andExpect(jsonPath("$.absenceTrends.followupsByStatus.OPEN").value(1))
                .andExpect(jsonPath("$.absenceTrends.followupsByStatus.RESOLVED").value(1))
                .andExpect(jsonPath("$.followupTasks.length()").value(2))
                .andExpect(jsonPath("$.followupTasks[0].groupName").value("Report Group"))
                .andExpect(jsonPath("$.exportHistory.length()").value(1))
                .andExpect(jsonPath("$.upcomingSessions.length()").value(1));

        when(access.canCoordinateGroup(actor, groupId)).thenReturn(false);
        mockMvc.perform(get("/api/v1/reports/responsible").param("groupId", groupId.toString())
                        .with(jwt().jwt(j -> j.subject("sub-report"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("GROUP_ACCESS_DENIED"));
    }

    @Test
    void groupAndAdminReportsEnforceAccessValidationAndAggregate() throws Exception {
        Instant now = Instant.now();
        when(access.canTeachGroup(actor, groupId)).thenReturn(true);
        when(classroom.sessionsInRange(eq(List.of(groupId)), any(), any())).thenReturn(List.of(
                session(UUID.randomUUID(), "COMPLETED", now.minusSeconds(86400), now.minusSeconds(80000)),
                session(UUID.randomUUID(), "PUBLISHED", now.plusSeconds(3600), null),
                session(UUID.randomUUID(), "CANCELLED", now.plusSeconds(7200), null)));
        when(classroom.groupAttendance(eq(actor), eq(groupId), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(new GroupAttendanceDto(groupId, LocalDate.now().minusDays(29), LocalDate.now(),
                        2, 1, 2, List.of(), List.of()));
        when(learning.correctionsByGroups(eq(List.of(groupId)), eq(List.of()))).thenReturn(List.of(
                correction(UUID.randomUUID(), UUID.randomUUID(), "OPEN", now.minusSeconds(100)),
                correction(UUID.randomUUID(), UUID.randomUUID(), "RESOLVED", now.minusSeconds(50)),
                correction(UUID.randomUUID(), UUID.randomUUID(), "DRAFT", now.minusSeconds(25))));
        when(learning.pendingSubmissions(List.of(groupId))).thenReturn(List.of(
                new LearningDtos.PendingSubmissionInternal(UUID.randomUUID(), UUID.randomUUID(), "واجب",
                        groupId, UUID.randomUUID(), 1, "SUBMITTED", false, now)));
        when(learning.activeAssignmentCount(groupId)).thenReturn(4);
        when(classroom.followupsByGroups(List.of(groupId))).thenReturn(List.of(
                new ClassroomDtos.FollowupInternal(UUID.randomUUID(), groupId, UUID.randomUUID(), "CONSECUTIVE",
                        "OPEN", 3, 3, now, null, null)));
        when(classroom.exportsByGroups(List.of(groupId))).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/reports/groups/{id}", groupId).with(jwt().jwt(j -> j.subject("sub-report"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionStats.total").value(3))
                .andExpect(jsonPath("$.sessionStats.completed").value(1))
                .andExpect(jsonPath("$.sessionStats.cancelled").value(1))
                .andExpect(jsonPath("$.sessionStats.attendanceFinalized").value(1))
                .andExpect(jsonPath("$.correctionsByStatus.OPEN").value(1))
                .andExpect(jsonPath("$.correctionsByStatus.RESOLVED").value(1))
                .andExpect(jsonPath("$.pendingAssignmentReviews").value(1))
                .andExpect(jsonPath("$.activeAssignments").value(4))
                .andExpect(jsonPath("$.followupsByStatus.OPEN").value(1))
                .andExpect(jsonPath("$.attendanceExportCount").value(0));

        mockMvc.perform(get("/api/v1/reports/groups/{id}", groupId)
                        .param("from", LocalDate.now().toString())
                        .param("to", LocalDate.now().minusDays(2).toString())
                        .with(jwt().jwt(j -> j.subject("sub-report"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCodes.VALIDATION_FAILED));
        mockMvc.perform(get("/api/v1/reports/groups/{id}", groupId)
                        .param("from", LocalDate.now().minusDays(400).toString())
                        .param("to", LocalDate.now().toString())
                        .with(jwt().jwt(j -> j.subject("sub-report"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCodes.VALIDATION_FAILED));

        when(access.canTeachGroup(actor, groupId)).thenReturn(false);
        when(access.canCoordinateGroup(actor, groupId)).thenReturn(false);
        mockMvc.perform(get("/api/v1/reports/groups/{id}", groupId).with(jwt().jwt(j -> j.subject("sub-report"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCodes.GROUP_ACCESS_DENIED));

        // Admin dashboard: forbidden for regular users, aggregated for platform admins.
        mockMvc.perform(get("/api/v1/reports/admin").with(jwt().jwt(j -> j.subject("sub-report"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCodes.FORBIDDEN));

        CurrentUser admin = new CurrentUser(UUID.randomUUID(), "sub-admin", "admin@test.local", "Admin",
                Set.of("ROLE_PLATFORM_ADMIN"), true);
        when(currentUserService.requireCurrentUser()).thenReturn(admin);
        when(access.userStats()).thenReturn(new AccessDtos.UserStats(10, 8, 2));
        when(access.groupStats()).thenReturn(new AccessDtos.GroupStats(4, 3, 1));
        when(classroom.sessionStats()).thenReturn(new ClassroomDtos.SessionStats(20, 2, 15));
        when(learning.stats()).thenReturn(new LearningDtos.LearningStats(7, 5));
        when(notifications.stats()).thenReturn(new NotificationDtos.NotificationStats(30, Map.of("SENT", 28L, "FAILED", 2L)));
        when(adminInternalClient.outboxSummary()).thenReturn(Map.of("PENDING", 1L, "PROCESSED", 9L));
        when(quran.editionStats()).thenReturn(new QuranDtos.EditionStats(2, 1, List.of(
                new QuranDtos.DatasetSummary(UUID.randomUUID(), UUID.randomUUID(), "synthetic-1", "PUBLISHED",
                        true, 3, now, now))));

        mockMvc.perform(get("/api/v1/reports/admin").with(jwt().jwt(j -> j.subject("sub-admin"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usersTotal").value(10))
                .andExpect(jsonPath("$.usersActive").value(8))
                .andExpect(jsonPath("$.groupsTotal").value(4))
                .andExpect(jsonPath("$.groupsArchived").value(1))
                .andExpect(jsonPath("$.sessionsTotal").value(20))
                .andExpect(jsonPath("$.sessionsCancelled").value(2))
                .andExpect(jsonPath("$.resourcesAvailable").value(7))
                .andExpect(jsonPath("$.coursesTotal").value(5))
                .andExpect(jsonPath("$.outboxByStatus.PROCESSED").value(9))
                .andExpect(jsonPath("$.deliveryAttemptsByStatus.SENT").value(28))
                .andExpect(jsonPath("$.notificationsTotal").value(30))
                .andExpect(jsonPath("$.jobsEnabled").value(false))
                .andExpect(jsonPath("$.storageType").value("local"))
                .andExpect(jsonPath("$.integrations.emailEnabled").value(false))
                .andExpect(jsonPath("$.quran.editionsTotal").value(2))
                .andExpect(jsonPath("$.quran.recentDatasets[0].synthetic").value(true));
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
                "/api/v1/reports/me",
                "/api/v1/reports/teacher",
                "/api/v1/reports/responsible",
                "/api/v1/reports/admin",
                "/api/v1/reports/groups/{groupId}"
        )) {
            org.assertj.core.api.Assertions.assertThat(yaml).as("OpenAPI path " + path).contains(path + ":");
        }
    }

}
