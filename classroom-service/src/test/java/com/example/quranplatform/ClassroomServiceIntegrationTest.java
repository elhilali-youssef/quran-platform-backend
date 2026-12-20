package com.example.quranplatform;

import com.example.quranplatform.access.client.AccessDtos;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.attendance.dto.AbsenceScanResultDto;
import com.example.quranplatform.attendance.dto.AttendanceRecordInput;
import com.example.quranplatform.attendance.dto.BulkAttendanceMarkRequest;
import com.example.quranplatform.attendance.dto.PatchAbsenceFollowupRequest;
import com.example.quranplatform.attendance.dto.PatchAttendanceRequest;
import com.example.quranplatform.attendance.entity.AbsenceFollowupStatus;
import com.example.quranplatform.attendance.entity.AttendanceStatus;
import com.example.quranplatform.attendance.repository.AttendanceRecordRepository;
import com.example.quranplatform.attendance.service.AttendanceService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.outbox.OutboxEventRepository;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.group.dto.GroupInfo;
import com.example.quranplatform.group.entity.GroupStatus;
import com.example.quranplatform.identity.dto.UserSummary;
import com.example.quranplatform.learning.client.LearningDtos;
import com.example.quranplatform.learning.client.LearningInternalClient;
import com.example.quranplatform.quran.client.QuranInternalClient;
import com.example.quranplatform.quran.dto.AyahInfo;
import com.example.quranplatform.scheduling.dto.CreateScheduleRequest;
import com.example.quranplatform.scheduling.service.ScheduleService;
import com.example.quranplatform.session.dto.CreateSessionRequest;
import com.example.quranplatform.session.dto.SessionDto;
import com.example.quranplatform.session.dto.WorkspaceDto;
import com.example.quranplatform.session.entity.Session;
import com.example.quranplatform.session.entity.SessionStatus;
import com.example.quranplatform.session.repository.SessionRepository;
import com.example.quranplatform.session.service.SessionService;
import com.example.quranplatform.session.service.SessionWorkspaceService;
import com.example.quranplatform.support.TestDatabase;
import com.example.quranplatform.verse.dto.CreateVerseActivityRequest;
import com.example.quranplatform.verse.dto.PresentVerseActivityRequest;
import com.example.quranplatform.verse.dto.ReviewVerseActivityRequest;
import com.example.quranplatform.verse.dto.UpdateVerseActivityRequest;
import com.example.quranplatform.verse.dto.VerseActivityDto;
import com.example.quranplatform.verse.dto.VerseDefinition;
import com.example.quranplatform.verse.dto.VerseSection;
import com.example.quranplatform.verse.service.VerseActivityService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = ClassroomServiceApplication.class, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.liquibase.enabled=true",
        "app.jobs.enabled=false",
        "app.quran.auto-import-free-warsh=false",
        "app.quran.auto-import-free-warsh-audio=false",
        "app.security.issuer-uri=http://localhost:1/realms/test",
        "app.storage.local-path=/tmp/opencode/test-storage-classroom",
        "app.security.token-secret=test-secret"
})
@AutoConfigureMockMvc
@Transactional
class ClassroomServiceIntegrationTest {
    private static final String INTERNAL_KEY = "dev-internal-api-key-change-me";

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase::jdbcUrl);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> "http://localhost:1/realms/test");
    }

    @MockBean AccessInternalClient access;
    @MockBean LearningInternalClient learning;
    @MockBean QuranInternalClient quran;
    @MockBean CurrentUserService currentUserService;

    @Autowired MockMvc mockMvc;
    @Autowired ScheduleService scheduleService;
    @Autowired SessionService sessionService;
    @Autowired SessionWorkspaceService workspaceService;
    @Autowired AttendanceService attendanceService;
    @Autowired VerseActivityService verseService;
    @Autowired SessionRepository sessionRepository;
    @Autowired AttendanceRecordRepository attendanceRecordRepository;
    @Autowired OutboxEventRepository outboxRepository;

    private CurrentUser principal(UUID id, String label) {
        return new CurrentUser(id, "sub-" + label, label + "@test.local", label, Set.of(), false);
    }

    private GroupInfo groupInfo(UUID groupId, String name) {
        return new GroupInfo(groupId, name, "Africa/Casablanca", GroupStatus.ACTIVE);
    }

    private void stubSummaries() {
        lenient().when(access.getSummaries(anyCollection())).thenAnswer(inv -> {
            Collection<UUID> ids = inv.getArgument(0);
            Map<UUID, UserSummary> result = new HashMap<>();
            for (UUID id : ids) result.put(id, new UserSummary(id, "Student " + id.toString().substring(0, 4), id + "@test.local", "ar"));
            return result;
        });
    }

    private Session savedSession(UUID groupId, UUID creatorId, Instant start, SessionStatus status) {
        Session s = new Session();
        s.setGroupId(groupId);
        s.setScheduledStartAt(start);
        s.setScheduledEndAt(start.plus(1, ChronoUnit.HOURS));
        s.setTimezone("Africa/Casablanca");
        s.setTopic("جلسة سابقة");
        s.setStatus(status);
        s.setCreatedBy(creatorId);
        return sessionRepository.save(s);
    }

    @Test
    void liquibaseSchemaValidatesAndInternalApisRequireKey() throws Exception {
        mockMvc.perform(get("/internal/v1/stats/sessions"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(get("/internal/v1/stats/sessions").header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber());
    }

    @Test
    void scheduleGenerationIsIdempotentAndPreservesManuallyEditedOccurrences() {
        UUID groupId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        CurrentUser teacher = principal(teacherId, "teacher");
        GroupInfo group = groupInfo(groupId, "Scheduling");
        lenient().when(access.requireCanTeachGroup(teacher, groupId)).thenReturn(group);
        lenient().when(access.requireActiveGroup(groupId)).thenReturn(group);
        lenient().when(access.findInfo(groupId)).thenReturn(group);

        LocalDate today = LocalDate.now();
        var schedule = scheduleService.create(teacher, groupId,
                new CreateScheduleRequest(DayOfWeek.MONDAY, LocalTime.of(18, 0), LocalTime.of(19, 0),
                        "UTC", "https://meet.google.com/abc-defg-hij", today, today.plusDays(21), "حلقة"));

        int initial = groupSessions(groupId);
        assertThat(initial).isGreaterThanOrEqualTo(1).isLessThanOrEqualTo(4);

        scheduleService.generateFutureSessions();
        scheduleService.generateFutureSessions();
        assertThat(groupSessions(groupId)).isEqualTo(initial);

        Instant start = today.plusDays(30).atTime(18, 0).toInstant(java.time.ZoneOffset.UTC);
        Instant end = start.plusSeconds(3600);
        Session first = sessionService.createGeneratedOccurrence(groupId, schedule.id(), start, end, "UTC",
                "موضوع يدوي", null, "manual-key-1", teacherId);
        Session second = sessionService.createGeneratedOccurrence(groupId, schedule.id(), start, end, "UTC",
                "محاولة استبدال", null, "manual-key-1", teacherId);
        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(sessionRepository.findById(first.getId()).orElseThrow().getTopic()).isEqualTo("موضوع يدوي");
    }

    private int groupSessions(UUID groupId) {
        return sessionRepository.findByGroupIdAndScheduledStartAtBetweenOrderByScheduledStartAtAsc(groupId,
                Instant.now().minusSeconds(86400 * 365), Instant.now().plusSeconds(86400 * 365)).size();
    }

    @Test
    void sessionListWorksWithOptionalTimeAndStatusFiltersOverHttp() throws Exception {
        UUID groupId = UUID.randomUUID();
        CurrentUser teacher = principal(UUID.randomUUID(), "filter-teacher");
        when(currentUserService.requireCurrentUser()).thenReturn(teacher);

        Instant start = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        Session planned = savedSession(groupId, teacher.id(), start, SessionStatus.PLANNED);
        Session published = savedSession(groupId, teacher.id(), start.plus(1, ChronoUnit.DAYS), SessionStatus.PUBLISHED);

        mockMvc.perform(get("/api/v1/groups/{groupId}/sessions", groupId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));

        mockMvc.perform(get("/api/v1/groups/{groupId}/sessions", groupId)
                        .param("from", start.toString())
                        .param("to", start.plus(12, ChronoUnit.HOURS).toString())
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(planned.getId().toString()));

        mockMvc.perform(get("/api/v1/groups/{groupId}/sessions", groupId)
                        .param("status", "PUBLISHED")
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(published.getId().toString()));
    }

    @Test
    void sessionPublishAndCancelRecordOutboxEventsAndRespectGroupAccess() {
        UUID groupId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        CurrentUser teacher = principal(teacherId, "teacher");
        CurrentUser outsider = principal(UUID.randomUUID(), "outsider");
        GroupInfo group = groupInfo(groupId, "Session lifecycle");
        lenient().when(access.requireCanTeachGroup(teacher, groupId)).thenReturn(group);
        lenient().when(access.requireActiveGroup(groupId)).thenReturn(group);
        lenient().when(access.requireCanTeachGroup(outsider, groupId))
                .thenThrow(new ApiException(org.springframework.http.HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "denied"));

        Instant start = Instant.now().plusSeconds(3600).truncatedTo(ChronoUnit.SECONDS);
        SessionDto planned = sessionService.createOneOff(teacher, groupId,
                new CreateSessionRequest("مراجعة", "أهداف", start, start.plusSeconds(3600),
                        "Africa/Casablanca", "https://meet.google.com/abc-defg-hij", null, false, null));
        assertThat(planned.status()).isEqualTo("PLANNED");
        assertThat(outboxRepository.findAll()).anyMatch(e -> e.getEventType().equals("SESSION_CREATED"));

        SessionDto published = sessionService.publish(teacher, planned.id());
        assertThat(published.status()).isEqualTo("PUBLISHED");
        assertThat(published.publishedAt()).isNotNull();
        assertThat(outboxRepository.findAll()).anyMatch(e -> e.getEventType().equals("SESSION_PUBLISHED"));

        assertThatThrownBy(() -> sessionService.publish(teacher, planned.id()))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.INVALID_STATE);
        assertThatThrownBy(() -> sessionService.get(outsider, planned.id()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);
        assertThatThrownBy(() -> sessionService.createOneOff(outsider, groupId,
                new CreateSessionRequest("x", null, start, start.plusSeconds(3600), "UTC", null, null, false, null)))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.GROUP_ACCESS_DENIED);

        SessionDto cancelled = sessionService.cancel(teacher, planned.id(), new com.example.quranplatform.session.dto.CancelRequest("ظرف طارئ"));
        assertThat(cancelled.status()).isEqualTo("CANCELLED");
        assertThat(outboxRepository.findAll()).anyMatch(e -> e.getEventType().equals("SESSION_CANCELLED"));
    }

    @Test
    void partialIsDisabledAndFinalizedAttendanceIsImmutable() {
        UUID groupId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID s1 = UUID.randomUUID();
        UUID s2 = UUID.randomUUID();
        UUID outsider = UUID.randomUUID();
        CurrentUser teacher = principal(teacherId, "teacher");
        GroupInfo group = groupInfo(groupId, "Finalization");
        lenient().when(access.requireCanTeachGroup(teacher, groupId)).thenReturn(group);
        lenient().when(access.requireActiveGroup(groupId)).thenReturn(group);
        lenient().when(access.canTeachGroup(teacher, groupId)).thenReturn(true);
        lenient().when(access.canCoordinateGroup(teacher, groupId)).thenReturn(false);
        lenient().when(access.findInfo(groupId)).thenReturn(group);
        lenient().when(access.activeStudentIds(eq(groupId), any(LocalDate.class))).thenReturn(List.of(s1, s2));
        lenient().when(access.wasStudentInGroup(any(), eq(groupId), any(LocalDate.class))).thenAnswer(inv -> {
            UUID sid = inv.getArgument(0);
            return sid.equals(s1) || sid.equals(s2);
        });
        stubSummaries();

        Instant start = Instant.now().plusSeconds(600).truncatedTo(ChronoUnit.SECONDS);
        SessionDto session = sessionService.createOneOff(teacher, groupId,
                new CreateSessionRequest("جلسة", null, start, start.plusSeconds(3600),
                        "Africa/Casablanca", null, null, false, null));

        assertThatThrownBy(() -> attendanceService.markBulk(teacher, session.id(),
                new BulkAttendanceMarkRequest(List.of(new AttendanceRecordInput(s1, AttendanceStatus.PARTIAL, null)))))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.VALIDATION_FAILED);

        assertThatThrownBy(() -> attendanceService.markBulk(teacher, session.id(),
                new BulkAttendanceMarkRequest(List.of(new AttendanceRecordInput(outsider, AttendanceStatus.ABSENT, null)))))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.VALIDATION_FAILED);

        // Step 1: only one of two students marked -> finalization blocked.
        attendanceService.markBulk(teacher, session.id(), new BulkAttendanceMarkRequest(List.of(
                new AttendanceRecordInput(s1, AttendanceStatus.PRESENT, null))));
        assertThatThrownBy(() -> attendanceService.finalizeAttendance(teacher, session.id()))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.VALIDATION_FAILED);

        var marked = attendanceService.markBulk(teacher, session.id(), new BulkAttendanceMarkRequest(List.of(
                new AttendanceRecordInput(s2, AttendanceStatus.LATE, "تأخر 5 دقائق"))));
        UUID recordId = marked.records().stream().filter(r -> r.studentId().equals(s1)).findFirst().orElseThrow().attendanceId();

        var finalized = attendanceService.finalizeAttendance(teacher, session.id());
        assertThat(finalized.finalized()).isTrue();
        assertThat(finalized.finalizedBy()).isEqualTo(teacherId);
        assertThat(attendanceRecordRepository.findBySessionIdOrderByCreatedAtAsc(session.id())).hasSize(2);

        assertThatThrownBy(() -> attendanceService.patchRecord(teacher, recordId,
                new PatchAttendanceRequest(AttendanceStatus.ABSENT, "تعديل")))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.INVALID_STATE);
        assertThatThrownBy(() -> attendanceService.markBulk(teacher, session.id(),
                new BulkAttendanceMarkRequest(List.of(new AttendanceRecordInput(s1, AttendanceStatus.ABSENT, null)))))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.INVALID_STATE);
        assertThatThrownBy(() -> attendanceService.finalizeAttendance(teacher, session.id()))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.INVALID_STATE);
    }

    @Test
    void absenceThresholdsExcludeExcusedAndAreIdempotentlyCreated() {
        UUID groupId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID absent3 = UUID.randomUUID();
        UUID excusedOne = UUID.randomUUID();
        CurrentUser teacher = principal(teacherId, "teacher");
        GroupInfo group = groupInfo(groupId, "Attendance");
        LocalDate today = LocalDate.now();
        ZoneId zone = ZoneId.of(group.timezone());

        lenient().when(access.requireCanTeachGroup(teacher, groupId)).thenReturn(group);
        lenient().when(access.requireActiveGroup(groupId)).thenReturn(group);
        lenient().when(access.canTeachGroup(teacher, groupId)).thenReturn(true);
        lenient().when(access.canCoordinateGroup(teacher, groupId)).thenReturn(false);
        lenient().when(access.findInfo(groupId)).thenReturn(group);
        lenient().when(access.activeStudentIds(eq(groupId), any(LocalDate.class))).thenReturn(List.of(absent3, excusedOne));
        lenient().when(access.wasStudentInGroup(any(), eq(groupId), any(LocalDate.class))).thenAnswer(inv -> {
            UUID sid = inv.getArgument(0);
            return sid.equals(absent3) || sid.equals(excusedOne);
        });
        lenient().when(access.activeGroups()).thenReturn(List.of(group));
        stubSummaries();

        List<Session> sessions = List.of(
                savedSession(groupId, teacherId, today.minusDays(8).atTime(18, 0).atZone(zone).toInstant(), SessionStatus.COMPLETED),
                savedSession(groupId, teacherId, today.minusDays(9).atTime(18, 0).atZone(zone).toInstant(), SessionStatus.COMPLETED),
                savedSession(groupId, teacherId, today.minusDays(10).atTime(18, 0).atZone(zone).toInstant(), SessionStatus.COMPLETED));
        for (int i = 0; i < sessions.size(); i++) {
            Session s = sessions.get(i);
            attendanceService.markBulk(teacher, s.getId(), new BulkAttendanceMarkRequest(List.of(
                    new AttendanceRecordInput(absent3, AttendanceStatus.ABSENT, null),
                    new AttendanceRecordInput(excusedOne, i == 0 ? AttendanceStatus.EXCUSED : AttendanceStatus.ABSENT, null))));
        }

        AbsenceScanResultDto firstScan = attendanceService.scanGroup(teacher, groupId);
        assertThat(firstScan.followupsCreated()).isEqualTo(1);
        var followups = attendanceService.listFollowups(teacher, groupId, null);
        assertThat(followups).hasSize(1);
        assertThat(followups.get(0).studentId()).isEqualTo(absent3);
        assertThat(followups.get(0).triggerType()).isEqualTo("CONSECUTIVE");
        assertThat(followups.get(0).consecutiveAbsences()).isEqualTo(3);
        assertThat(followups.get(0).status()).isEqualTo(AbsenceFollowupStatus.OPEN.name());

        AbsenceScanResultDto secondScan = attendanceService.scanGroup(teacher, groupId);
        assertThat(secondScan.followupsCreated()).isZero();
        assertThat(attendanceService.listFollowups(teacher, groupId, null)).hasSize(1);
        assertThat(outboxRepository.findAll()).anyMatch(e -> e.getEventType().equals("ABSENCE_FOLLOWUP_CREATED"));

        var acknowledged = attendanceService.patchFollowup(teacher, followups.get(0).id(),
                new PatchAbsenceFollowupRequest(AbsenceFollowupStatus.ACKNOWLEDGED, "تم التواصل"));
        assertThat(acknowledged.status()).isEqualTo("ACKNOWLEDGED");
        var resolved = attendanceService.patchFollowup(teacher, followups.get(0).id(),
                new PatchAbsenceFollowupRequest(AbsenceFollowupStatus.RESOLVED, "تمت المعالجة"));
        assertThat(resolved.status()).isEqualTo("RESOLVED");
        assertThatThrownBy(() -> attendanceService.patchFollowup(teacher, followups.get(0).id(),
                new PatchAbsenceFollowupRequest(AbsenceFollowupStatus.ACKNOWLEDGED, null)))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.INVALID_STATE);
    }

    @Test
    void studentSubmitsTypedVerseActivityWithDefinitionsAndSectionsAndTeacherCanReviewAndPresent() {
        UUID groupId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID editionId = UUID.randomUUID();
        UUID ayahId = UUID.randomUUID();
        CurrentUser teacher = principal(teacherId, "verse-teacher");
        CurrentUser student = principal(studentId, "verse-student");
        GroupInfo group = groupInfo(groupId, "Verse Group");
        AyahInfo ayah = new AyahInfo(ayahId, editionId, 1, 1, "بسم الله", 1, 1, 1);
        LocalDate today = LocalDate.now();

        lenient().when(access.requireCanTeachGroup(teacher, groupId)).thenReturn(group);
        lenient().when(access.requireActiveGroup(groupId)).thenReturn(group);
        lenient().when(access.findInfo(groupId)).thenReturn(group);
        lenient().when(access.canTeachGroup(teacher, groupId)).thenReturn(true);
        lenient().when(access.canCoordinateGroup(teacher, groupId)).thenReturn(false);
        lenient().when(access.canViewGroup(teacher, groupId)).thenReturn(true);
        lenient().when(access.isActiveStudentInGroup(studentId, groupId, today)).thenReturn(true);
        lenient().when(access.isActiveStudentInGroup(eq(studentId), eq(groupId), any(LocalDate.class))).thenReturn(true);
        lenient().when(access.wasStudentInGroup(eq(studentId), eq(groupId), any(LocalDate.class))).thenReturn(true);
        lenient().when(access.activeStudentIds(eq(groupId), any(LocalDate.class))).thenReturn(List.of(studentId));
        lenient().when(access.rolesInGroup(teacher, groupId, today)).thenReturn(Set.of("TEACHER"));
        lenient().when(access.rolesInGroup(student, groupId, today)).thenReturn(Set.of("STUDENT"));
        lenient().when(quran.requireAyahById(ayahId)).thenReturn(ayah);
        lenient().when(learning.correctionsBySession(any())).thenReturn(List.of());
        lenient().when(learning.readableResourcesForGroup(any(), any())).thenReturn(List.of());
        lenient().when(learning.blackboardSummariesForSession(any(), any())).thenReturn(List.of());
        lenient().when(learning.workspacePanel(any())).thenReturn(new LearningDtos.WorkspaceAssignmentsPanel(0, 0, 0, List.of()));

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        SessionDto session = sessionService.createOneOff(teacher, groupId,
                new CreateSessionRequest("جلسة تدبر", null, start, start.plus(1, ChronoUnit.HOURS),
                        "Africa/Casablanca", null, null, true, start.minus(1, ChronoUnit.HOURS)));

        VerseActivityDto created = verseService.create(student, session.id(),
                new CreateVerseActivityRequest(ayahId, editionId, null, null, null, "تدبر في بداية السورة",
                        "AYAH_STOPPED_ME",
                        List.of(new VerseDefinition("الفاتحة", "أم الكتاب")),
                        List.of(new VerseSection("المعنى الإجمالي", "افتتاح السورة بحمد الله"))));

        assertThat(created.activityType()).isEqualTo("AYAH_STOPPED_ME");
        assertThat(created.ayahText()).isNotBlank();
        assertThat(created.definitions()).hasSize(1);
        assertThat(created.definitions().get(0).term()).isEqualTo("الفاتحة");
        assertThat(created.sections()).hasSize(1);
        assertThat(created.sections().get(0).title()).isEqualTo("المعنى الإجمالي");

        WorkspaceDto studentWorkspace = workspaceService.get(student, session.id());
        assertThat(studentWorkspace.verseActivity().items()).hasSize(1);
        assertThat(studentWorkspace.verseActivity().items().get(0).activityType()).isEqualTo("AYAH_STOPPED_ME");
        assertThat(studentWorkspace.verseActivity().items().get(0).definitions()).hasSize(1);
        assertThat(studentWorkspace.verseActivity().items().get(0).sections()).hasSize(1);
        assertThat(studentWorkspace.verseActivity().items().get(0).ayahText()).isNotBlank();

        VerseActivityDto updated = verseService.update(student, created.id(),
                new UpdateVerseActivityRequest(ayahId, null, "تدبر موسّع", "TADABBUR",
                        List.of(new VerseDefinition("الحمد", "الثناء")),
                        List.of(new VerseSection("الوقفات", "ثلاث وقفات"))));
        assertThat(updated.activityType()).isEqualTo("TADABBUR");
        assertThat(updated.reflectionText()).isEqualTo("تدبر موسّع");
        assertThat(updated.definitions()).extracting(VerseDefinition::term).containsExactly("الحمد");
        assertThat(updated.sections()).extracting(VerseSection::title).containsExactly("الوقفات");

        WorkspaceDto teacherWorkspace = workspaceService.get(teacher, session.id());
        assertThat(teacherWorkspace.verseActivity().items()).hasSize(1);
        assertThat(teacherWorkspace.verseActivity().items().get(0).reflectionText()).isEqualTo("تدبر موسّع");
        assertThat(teacherWorkspace.verseActivity().items().get(0).definitions()).hasSize(1);
        assertThat(teacherWorkspace.verseActivity().items().get(0).sections()).hasSize(1);

        VerseActivityDto reviewed = verseService.review(teacher, created.id(), new ReviewVerseActivityRequest("أحسنت"));
        assertThat(reviewed.status()).isEqualTo("REVIEWED");
        assertThat(reviewed.teacherFeedback()).isEqualTo("أحسنت");
        WorkspaceDto afterReview = workspaceService.get(student, session.id());
        assertThat(afterReview.verseActivity().items().get(0).teacherFeedback()).isEqualTo("أحسنت");

        VerseActivityDto presented = verseService.markPresented(teacher, created.id(), new PresentVerseActivityRequest(1));
        assertThat(presented.status()).isEqualTo("PRESENTED");
        assertThat(presented.presentedOrder()).isEqualTo(1);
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
                "/api/v1/groups/{groupId}/schedules",
                "/api/v1/schedules/{scheduleId}",
                "/api/v1/groups/{groupId}/sessions",
                "/api/v1/sessions/{sessionId}",
                "/api/v1/sessions/{sessionId}/workspace",
                "/api/v1/sessions/{sessionId}/summary",
                "/api/v1/sessions/{sessionId}/attendance",
                "/api/v1/sessions/{sessionId}/attendance/finalize",
                "/api/v1/groups/{groupId}/attendance",
                "/api/v1/attendance/{attendanceId}",
                "/api/v1/attendance/exports/{exportId}",
                "/api/v1/attendance/exports/{exportId}/download",
                "/api/v1/groups/{groupId}/absence-followups",
                "/api/v1/absence-followups/{followupId}",
                "/api/v1/sessions/{sessionId}/verse-activities",
                "/api/v1/verse-activities/{activityId}",
                "/api/v1/verse-activities/{activityId}/review",
                "/api/v1/verse-activities/{activityId}/mark-presented",
                "/api/v1/students/me/verse-activities"
        )) {
            org.assertj.core.api.Assertions.assertThat(yaml).as("OpenAPI path " + path).contains(path + ":");
        }
    }

}
