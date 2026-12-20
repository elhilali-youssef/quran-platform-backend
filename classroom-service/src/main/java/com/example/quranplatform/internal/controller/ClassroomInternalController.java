package com.example.quranplatform.internal.controller;

import io.swagger.v3.oas.annotations.Hidden;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.attendance.dto.GroupAttendanceDto;
import com.example.quranplatform.attendance.entity.AbsenceFollowup;
import com.example.quranplatform.attendance.entity.AttendanceRecord;
import com.example.quranplatform.attendance.repository.AbsenceFollowupRepository;
import com.example.quranplatform.attendance.repository.AttendanceExportRepository;
import com.example.quranplatform.attendance.repository.AttendanceRecordRepository;
import com.example.quranplatform.attendance.service.AttendanceService;
import com.example.quranplatform.classroom.client.ClassroomDtos;
import com.example.quranplatform.common.api.ActorRef;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.session.entity.Session;
import com.example.quranplatform.session.entity.SessionStatus;
import com.example.quranplatform.session.repository.SessionRepository;
import com.example.quranplatform.session.repository.SessionSummaryRepository;
import com.example.quranplatform.session.service.SessionService;
import com.example.quranplatform.verse.repository.VerseActivityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Service-to-service APIs owned by classroom-service (sessions, attendance, verse activities). */
@Hidden
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class ClassroomInternalController {
    private final SessionRepository sessionRepository;
    private final SessionSummaryRepository summaryRepository;
    private final SessionService sessionService;
    private final AccessInternalClient access;
    private final VerseActivityRepository verseActivityRepository;
    private final AbsenceFollowupRepository followupRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final AttendanceExportRepository exportRepository;
    private final AttendanceService attendanceService;

    private ClassroomDtos.SessionInternal toInternal(Session s) {
        return new ClassroomDtos.SessionInternal(s.getId(), s.getGroupId(), s.getScheduleId(), s.getScheduledStartAt(),
                s.getScheduledEndAt(), s.getTimezone(), s.getTopic(), s.getObjectives(), s.getMeetUrl(),
                s.getMeetSpaceResourceName(), s.getStatus().name(), s.getPublishedAt(), s.getCancelledAt(),
                s.getCancellationReason(), s.getCreatedBy(), s.isVerseActivityEnabled(), s.getVerseActivityDeadline(),
                s.getAttendanceFinalizedAt(), s.getAttendanceFinalizedBy(), s.getCreatedAt(), s.getUpdatedAt(),
                summaryRepository.findBySessionId(s.getId()).isPresent());
    }

    @GetMapping("/sessions/{id}")
    public ClassroomDtos.SessionInternal session(@PathVariable UUID id) {
        return toInternal(sessionService.requireSession(id));
    }

    @PostMapping("/sessions/{id}/visible")
    public ClassroomDtos.SessionInternal visible(@PathVariable UUID id, @RequestBody ActorRef actor) {
        return toInternal(sessionService.requireVisibleSession(actor.toCurrentUser(), id));
    }

    @PostMapping("/sessions/{id}/attendance-finalized")
    public void attendanceFinalized(@PathVariable UUID id, @RequestParam UUID actorId) {
        sessionService.markAttendanceFinalized(id, actorId);
    }

    @PostMapping("/sessions/upcoming-for")
    public List<ClassroomDtos.SessionInternal> upcomingFor(@RequestParam(defaultValue = "5") int limit,
                                                            @RequestBody ActorRef actor) {
        CurrentUser user = actor.toCurrentUser();
        List<UUID> groupIds = access.accessibleGroupIds(user, LocalDate.now());
        if (groupIds.isEmpty()) return List.of();
        return sessionRepository.findUpcoming(groupIds, Instant.now(),
                        List.of(SessionStatus.PLANNED, SessionStatus.PUBLISHED, SessionStatus.LIVE),
                        PageRequest.of(0, Math.max(1, limit))).stream().map(this::toInternal).toList();
    }

    @PostMapping("/sessions/upcoming-groups")
    public List<ClassroomDtos.SessionInternal> upcomingGroups(@RequestBody ClassroomDtos.UpcomingQuery query) {
        if (query == null || query.groupIds() == null || query.groupIds().isEmpty()) return List.of();
        return sessionRepository.findUpcoming(query.groupIds(), Instant.now(),
                        List.of(SessionStatus.PLANNED, SessionStatus.PUBLISHED, SessionStatus.LIVE),
                        PageRequest.of(0, Math.max(1, query.limit()))).stream().map(this::toInternal).toList();
    }

    @PostMapping("/sessions/range")
    public List<ClassroomDtos.SessionInternal> range(@RequestBody ClassroomDtos.RangeQuery query) {
        if (query == null || query.groupIds() == null || query.groupIds().isEmpty()) return List.of();
        return sessionRepository.findByGroupIdInAndScheduledStartAtBetweenOrderByScheduledStartAtAsc(
                query.groupIds(), query.from(), query.to()).stream().map(this::toInternal).toList();
    }

    @GetMapping("/sessions/due-reminders")
    public List<ClassroomDtos.SessionInternal> dueReminders(@RequestParam Instant from, @RequestParam Instant to) {
        return sessionRepository.findDueReminders(List.of(SessionStatus.PUBLISHED, SessionStatus.PLANNED), from, to)
                .stream().map(this::toInternal).toList();
    }

    @GetMapping("/sessions/due-verse-deadlines")
    public List<ClassroomDtos.SessionInternal> dueVerseDeadlines(@RequestParam Instant from, @RequestParam Instant to) {
        return sessionRepository.findDueVerseDeadlines(from, to).stream().map(this::toInternal).toList();
    }

    @GetMapping("/verse-activities/session/{sessionId}/student-ids")
    public List<UUID> verseStudentIds(@PathVariable UUID sessionId) {
        Set<UUID> ids = new LinkedHashSet<>();
        verseActivityRepository.findBySessionIdOrderByPresentedOrderAscCreatedAtAsc(sessionId)
                .forEach(a -> ids.add(a.getStudentId()));
        return new ArrayList<>(ids);
    }

    @PostMapping("/attendance/followups/by-groups")
    public List<ClassroomDtos.FollowupInternal> followupsByGroups(@RequestBody List<UUID> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) return List.of();
        return followupRepository.findByGroupIdInOrderByDetectedAtDesc(groupIds).stream()
                .map(this::toFollowup).toList();
    }

    private ClassroomDtos.FollowupInternal toFollowup(AbsenceFollowup f) {
        return new ClassroomDtos.FollowupInternal(f.getId(), f.getGroupId(), f.getStudentId(),
                f.getTriggerType().name(), f.getStatus().name(), f.getConsecutiveAbsences(), f.getRollingAbsences(),
                f.getDetectedAt(), f.getHandledBy(), f.getHandledAt());
    }

    @PostMapping("/attendance/status-counts")
    public ClassroomDtos.AttendanceStatusCounts statusCounts(@RequestBody ClassroomDtos.RangeQuery query) {
        if (query == null || query.groupIds() == null || query.groupIds().isEmpty()) {
            return new ClassroomDtos.AttendanceStatusCounts(Map.of());
        }
        List<Session> sessions = sessionRepository.findByGroupIdInAndScheduledStartAtBetweenOrderByScheduledStartAtAsc(
                query.groupIds(), query.from(), query.to()).stream()
                .filter(s -> s.getStatus() != SessionStatus.CANCELLED).toList();
        if (sessions.isEmpty()) return new ClassroomDtos.AttendanceStatusCounts(Map.of());
        Set<UUID> sessionIds = new LinkedHashSet<>();
        for (Session s : sessions) sessionIds.add(s.getId());
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (AttendanceRecord r : attendanceRecordRepository.findBySessionIdIn(sessionIds)) {
            counts.merge(r.getStatus().name(), 1, Integer::sum);
        }
        return new ClassroomDtos.AttendanceStatusCounts(counts);
    }

    @PostMapping("/attendance/exports/by-groups")
    public List<ClassroomDtos.ExportInternal> exportsByGroups(@RequestBody List<UUID> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) return List.of();
        return exportRepository.findByGroupIdInOrderByGeneratedAtDesc(groupIds).stream()
                .map(e -> new ClassroomDtos.ExportInternal(e.getId(), e.getSessionId(), e.getGroupId(), e.getFormat(),
                        e.getStatus(), e.getSizeBytes(), e.getRequestedBy(), e.getGeneratedAt()))
                .toList();
    }

    @PostMapping("/attendance/group-summary")
    public GroupAttendanceDto groupSummary(@RequestParam UUID groupId,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                           @RequestBody ActorRef actor) {
        return attendanceService.groupAttendance(actor.toCurrentUser(), groupId, from, to);
    }

    @GetMapping("/stats/sessions")
    public ClassroomDtos.SessionStats sessionStats() {
        return new ClassroomDtos.SessionStats(sessionRepository.count(),
                sessionRepository.countByStatus(SessionStatus.CANCELLED),
                sessionRepository.countByStatus(SessionStatus.COMPLETED));
    }
}
