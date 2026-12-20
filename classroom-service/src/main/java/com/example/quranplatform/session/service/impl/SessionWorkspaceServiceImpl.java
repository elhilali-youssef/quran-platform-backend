package com.example.quranplatform.session.service.impl;

import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.attendance.entity.AttendanceRecord;
import com.example.quranplatform.attendance.repository.AttendanceRecordRepository;
import com.example.quranplatform.blackboard.dto.BoardSummaryDto;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.group.dto.GroupInfo;
import com.example.quranplatform.learning.client.LearningDtos;
import com.example.quranplatform.learning.client.LearningInternalClient;
import com.example.quranplatform.quran.client.QuranInternalClient;
import com.example.quranplatform.resource.dto.ResourceDto;
import com.example.quranplatform.session.dto.AssignmentItem;
import com.example.quranplatform.session.dto.AssignmentsPanel;
import com.example.quranplatform.session.dto.AttendancePanel;
import com.example.quranplatform.session.dto.CorrectionItem;
import com.example.quranplatform.session.dto.CorrectionsPanel;
import com.example.quranplatform.session.dto.GroupContext;
import com.example.quranplatform.session.dto.MeetingInfo;
import com.example.quranplatform.session.dto.Permissions;
import com.example.quranplatform.session.dto.QuranRefDto;
import com.example.quranplatform.session.dto.SummaryDto;
import com.example.quranplatform.session.dto.VerseActivityItem;
import com.example.quranplatform.session.dto.VerseActivityPanel;
import com.example.quranplatform.session.dto.ViewerContext;
import com.example.quranplatform.session.dto.WorkspaceDto;
import com.example.quranplatform.session.entity.Session;
import com.example.quranplatform.session.entity.SessionStatus;
import com.example.quranplatform.session.entity.SessionSummary;
import com.example.quranplatform.session.repository.SessionQuranReferenceRepository;
import com.example.quranplatform.session.repository.SessionSummaryRepository;
import com.example.quranplatform.session.service.MeetingProvider;
import com.example.quranplatform.session.service.SessionService;
import com.example.quranplatform.session.service.SessionWorkspaceService;
import com.example.quranplatform.verse.dto.VerseDefinition;
import com.example.quranplatform.verse.dto.VerseSection;
import com.example.quranplatform.verse.entity.VerseActivity;
import com.example.quranplatform.verse.entity.VerseActivityStatus;
import com.example.quranplatform.verse.entity.VerseActivityType;
import com.example.quranplatform.verse.repository.VerseActivityRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Purpose-built read model for the session classroom workspace. Data owned by other services
 * (group access, learning content, Quran text) is composed through internal HTTP clients.
 */
@Service
@RequiredArgsConstructor
public class SessionWorkspaceServiceImpl implements SessionWorkspaceService {
    private static final List<String> CORRECTION_STATUSES = List.of("DRAFT", "OPEN", "PRACTICED", "RESOLVED");

    private final SessionService sessionService;
    private final SessionSummaryRepository summaryRepository;
    private final SessionQuranReferenceRepository quranReferenceRepository;
    private final AccessInternalClient groupAccess;
    private final LearningInternalClient learningClient;
    private final AttendanceRecordRepository attendanceRepository;
    private final VerseActivityRepository verseActivityRepository;
    private final QuranInternalClient quranService;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final MeetingProvider meetingProvider;

    @Transactional(readOnly = true)
    public WorkspaceDto get(CurrentUser actor, UUID sessionId) {
        Session session = sessionService.requireVisibleSession(actor, sessionId);
        GroupInfo group = groupAccess.findInfo(session.getGroupId());
        if (group == null) throw ApiException.notFound("Group");
        LocalDate sessionDate = session.scheduledLocalDate();
        LocalDate today = LocalDate.now();
        boolean admin = actor.platformAdmin();
        boolean canTeach = admin || groupAccess.canTeachGroup(actor, session.getGroupId());
        boolean canCoordinate = admin || groupAccess.canCoordinateGroup(actor, session.getGroupId());
        boolean activeStudent = groupAccess.isActiveStudentInGroup(actor.id(), session.getGroupId(), today)
                || groupAccess.isActiveStudentInGroup(actor.id(), session.getGroupId(), sessionDate);
        boolean wasStudent = groupAccess.wasStudentInGroup(actor.id(), session.getGroupId(), sessionDate);
        boolean teacherOrAdmin = canTeach || admin;

        Set<String> roles = new LinkedHashSet<>();
        if (admin) roles.add("ADMIN");
        roles.addAll(groupAccess.rolesInGroup(actor, session.getGroupId(), today));
        if (canTeach && !roles.contains("TEACHER") && !roles.contains("ADMIN")) roles.add("SUBSTITUTE_TEACHER");
        if (wasStudent && !roles.contains("STUDENT") && roles.isEmpty()) roles.add("FORMER_STUDENT");

        boolean canViewCorrections = teacherOrAdmin
                || (properties.getPolicy().isResponsibleCanViewCorrections() && canCoordinate);
        boolean canReviewVerse = teacherOrAdmin
                || (properties.getPolicy().isResponsibleCanReviewVerseActivity() && canCoordinate);
        boolean canManageAttendance = admin || canCoordinate
                || (properties.getPolicy().isTeacherCanMarkAttendance() && canTeach);
        boolean canManageBlackboards = teacherOrAdmin;
        boolean sessionOpenForEdits = session.getStatus() != SessionStatus.CANCELLED && session.getStatus() != SessionStatus.COMPLETED;
        boolean attendanceFinalized = session.getAttendanceFinalizedAt() != null;
        boolean deadlinePassed = session.getVerseActivityDeadline() != null && Instant.now().isAfter(session.getVerseActivityDeadline());

        CorrectionsPanel correctionsPanel = buildCorrections(actor, session, canViewCorrections, teacherOrAdmin, canCoordinate);
        boolean hasOwnActivity = false;
        List<VerseActivity> activities = verseActivityRepository.findBySessionIdOrderByPresentedOrderAscCreatedAtAsc(sessionId);
        for (VerseActivity a : activities) {
            if (a.getStudentId().equals(actor.id())) { hasOwnActivity = true; break; }
        }
        boolean canSubmitVerse = activeStudent && session.isVerseActivityEnabled()
                && session.getStatus() != SessionStatus.CANCELLED && !deadlinePassed && !hasOwnActivity;

        Permissions permissions = new Permissions(sessionOpenForEdits && teacherOrAdmin, canManageAttendance,
                canManageAttendance && !attendanceFinalized && session.getStatus() != SessionStatus.CANCELLED,
                canManageBlackboards && sessionOpenForEdits, true,
                teacherOrAdmin && sessionOpenForEdits, canViewCorrections,
                teacherOrAdmin && sessionOpenForEdits, teacherOrAdmin, canReviewVerse,
                canSubmitVerse, groupAccess.canManageGroup(actor, session.getGroupId()), teacherOrAdmin);

        List<QuranRefDto> quranRefs = quranReferenceRepository.findBySessionIdOrderByCreatedAtAsc(sessionId).stream()
                .map(r -> new QuranRefDto(r.getId(), r.getAyahId(), r.getEditionId(), r.getSurahNumber(),
                        r.getAyahNumber(), r.getNote()))
                .toList();
        List<ResourceDto> resources = learningClient.readableResourcesForGroup(actor, session.getGroupId());
        List<BoardSummaryDto> blackboards = learningClient.blackboardSummariesForSession(actor, sessionId);

        SummaryDto summary = null;
        SessionSummary summaryEntity = summaryRepository.findBySessionId(sessionId).orElse(null);
        if (summaryEntity != null && (summaryEntity.getStatus() == SessionSummary.SummaryStatus.PUBLISHED || teacherOrAdmin)) {
            summary = new SummaryDto(summaryEntity.getId(), summaryEntity.getSessionId(), summaryEntity.getSummaryText(),
                    summaryEntity.getLessonNotes(), summaryEntity.getStatus().name(), summaryEntity.getPublishedAt(),
                    summaryEntity.getPublishedBy(), summaryEntity.getCreatedBy(), summaryEntity.getUpdatedAt());
        }

        AttendancePanel attendancePanel = buildAttendance(actor, session, sessionDate, canManageAttendance || canTeach);
        AssignmentsPanel assignmentsPanel = buildAssignments(actor, sessionId, teacherOrAdmin, wasStudent, activeStudent);
        VerseActivityPanel versePanel = buildVerseActivity(actor, session, activities, canReviewVerse, teacherOrAdmin, deadlinePassed);

        return new WorkspaceDto(sessionService.toDto(session),
                new GroupContext(group.id(), group.name(), group.timezone(), group.status().name()),
                new ViewerContext(actor.id(), actor.fullName(), List.copyOf(roles), admin, activeStudent, canTeach, canCoordinate),
                permissions,
                new MeetingInfo(session.getMeetUrl(), session.getMeetSpaceResourceName(), meetingProvider.providerName()),
                quranRefs, resources, blackboards, summary, attendancePanel, correctionsPanel, assignmentsPanel, versePanel,
                Instant.now());
    }

    private CorrectionsPanel buildCorrections(CurrentUser actor, Session session, boolean canViewAll, boolean teacherOrAdmin,
                                              boolean canCoordinate) {
        List<LearningDtos.CorrectionInternal> all = learningClient.correctionsBySession(session.getId());
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String st : CORRECTION_STATUSES) counts.put(st, 0);
        List<CorrectionItem> items = new ArrayList<>();
        for (LearningDtos.CorrectionInternal c : all) {
            boolean visible;
            if (teacherOrAdmin) visible = true;
            else if (canViewAll && canCoordinate) visible = !"DRAFT".equals(c.status());
            else if (c.studentId().equals(actor.id())) visible = !"DRAFT".equals(c.status());
            else visible = false;
            if (!visible) continue;
            counts.merge(c.status(), 1, Integer::sum);
            if (teacherOrAdmin || c.studentId().equals(actor.id())) {
                items.add(new CorrectionItem(c.id(), c.studentId(), c.surahNumber(), c.ayahNumber(),
                        c.tajweedRuleId(), c.status(), c.publishedAt()));
            }
        }
        return new CorrectionsPanel(counts, items.size(), items);
    }

    private AttendancePanel buildAttendance(CurrentUser actor, Session session, LocalDate sessionDate, boolean fullView) {
        List<AttendanceRecord> existing = attendanceRepository.findBySessionIdOrderByCreatedAtAsc(session.getId());
        Set<UUID> roster = new LinkedHashSet<>(groupAccess.activeStudentIds(session.getGroupId(), sessionDate));
        Map<UUID, AttendanceRecord> byStudent = new HashMap<>();
        for (AttendanceRecord r : existing) {
            byStudent.put(r.getStudentId(), r);
            roster.add(r.getStudentId());
        }
        AttendanceRecord own = byStudent.get(actor.id());
        boolean finalized = session.getAttendanceFinalizedAt() != null;
        if (!fullView) {
            return new AttendancePanel(finalized, session.getAttendanceFinalizedAt(), session.getAttendanceFinalizedBy(),
                    0, 0, 0, own == null ? null : own.getStatus().name(), Map.of(), false);
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        int marked = 0;
        for (UUID sid : roster) {
            AttendanceRecord r = byStudent.get(sid);
            if (r != null) {
                marked++;
                counts.merge(r.getStatus().name(), 1, Integer::sum);
            }
        }
        return new AttendancePanel(finalized, session.getAttendanceFinalizedAt(), session.getAttendanceFinalizedBy(),
                roster.size(), marked, roster.size() - marked, own == null ? null : own.getStatus().name(), counts, true);
    }

    private AssignmentsPanel buildAssignments(CurrentUser actor, UUID sessionId, boolean teacherOrAdmin,
                                              boolean wasStudent, boolean activeStudent) {
        LearningDtos.WorkspaceAssignmentsPanel panel = learningClient.workspacePanel(
                new LearningDtos.WorkspaceAssignmentsQuery(sessionId, actor.id(), teacherOrAdmin, wasStudent, activeStudent));
        if (panel == null) return new AssignmentsPanel(0, 0, 0, List.of());
        List<AssignmentItem> items = panel.items() == null ? List.of() : panel.items().stream()
                .map(i -> new AssignmentItem(i.id(), i.title(), i.submissionType(), i.dueAt(), i.overdue(),
                        i.viewerStatus(), i.attempts(), i.pendingReviews()))
                .toList();
        return new AssignmentsPanel(panel.total(), panel.pendingReview(), panel.viewerNeedsAction(), items);
    }

    private VerseActivityPanel buildVerseActivity(CurrentUser actor, Session session, List<VerseActivity> activities,
                                                  boolean canReview, boolean teacherOrAdmin, boolean deadlinePassed) {
        int submitted = 0, presented = 0, pendingReview = 0;
        String viewerStatus = null;
        List<VerseActivityItem> items = new ArrayList<>();
        for (VerseActivity a : activities) {
            if (a.getStudentId().equals(actor.id())) viewerStatus = a.getStatus().name();
            if (a.getStatus() == VerseActivityStatus.PRESENTED) presented++;
            else if (a.getStatus() == VerseActivityStatus.REVIEWED) submitted++;
            else { submitted++; pendingReview++; }
            boolean visible = canReview || a.getStudentId().equals(actor.id());
            if (visible) {
                String ayahText = null;
                try { ayahText = quranService.requireAyahById(a.getAyahId()).text(); } catch (ApiException ignored) { }
                items.add(new VerseActivityItem(a.getId(), a.getStudentId(), a.getEditionId(), a.getAyahId(),
                        a.getSurahNumber(), a.getAyahNumber(), ayahText,
                        a.getActivityType() == null ? VerseActivityType.TADABBUR.name() : a.getActivityType().name(),
                        readDefinitions(a.getDefinitionsJson()), readSections(a.getSectionsJson()),
                        a.getSpeechText(), a.getReflectionText(), a.getTeacherFeedback(), a.getStatus().name(),
                        a.getSpeechText() != null && !a.getSpeechText().isBlank(),
                        a.getReflectionText() != null && !a.getReflectionText().isBlank(),
                        a.getPresentedOrder(), a.getSubmittedAt()));
            }
        }
        return new VerseActivityPanel(session.isVerseActivityEnabled(), session.getVerseActivityDeadline(), deadlinePassed,
                viewerStatus, submitted, presented, pendingReview, items);
    }

    private List<VerseDefinition> readDefinitions(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return objectMapper.readValue(json, new TypeReference<List<VerseDefinition>>() {}); }
        catch (Exception e) { return List.of(); }
    }

    private List<VerseSection> readSections(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return objectMapper.readValue(json, new TypeReference<List<VerseSection>>() {}); }
        catch (Exception e) { return List.of(); }
    }
}
