package com.example.quranplatform.reporting.service.impl;

import com.example.quranplatform.access.client.AccessDtos;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.assignment.dto.StudentAssignmentDto;
import com.example.quranplatform.classroom.client.ClassroomDtos;
import com.example.quranplatform.classroom.client.ClassroomInternalClient;
import com.example.quranplatform.common.admin.AdminInternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.group.dto.GroupInfo;
import com.example.quranplatform.learning.client.LearningDtos;
import com.example.quranplatform.learning.client.LearningInternalClient;
import com.example.quranplatform.notification.client.NotificationDtos;
import com.example.quranplatform.notification.client.NotificationInternalClient;
import com.example.quranplatform.quran.client.QuranDtos;
import com.example.quranplatform.quran.client.QuranInternalClient;
import com.example.quranplatform.reporting.dto.AbsenceTrends;
import com.example.quranplatform.reporting.dto.ActivityItem;
import com.example.quranplatform.reporting.dto.AdminDatasetSummaryDto;
import com.example.quranplatform.reporting.dto.AdminIntegrationsDto;
import com.example.quranplatform.reporting.dto.AdminQuranDto;
import com.example.quranplatform.reporting.dto.AdminReportDto;
import com.example.quranplatform.reporting.dto.AssignmentStats;
import com.example.quranplatform.reporting.dto.AttendanceCompletion;
import com.example.quranplatform.reporting.dto.CorrectionSummary;
import com.example.quranplatform.reporting.dto.ExportHistoryItem;
import com.example.quranplatform.reporting.dto.FollowupTask;
import com.example.quranplatform.reporting.dto.GroupOverview;
import com.example.quranplatform.reporting.dto.GroupReportDto;
import com.example.quranplatform.reporting.dto.GroupSessionStats;
import com.example.quranplatform.reporting.dto.PendingAssignment;
import com.example.quranplatform.reporting.dto.PendingAttendanceItem;
import com.example.quranplatform.reporting.dto.PendingCorrectionItem;
import com.example.quranplatform.reporting.dto.ReadingPositionSummary;
import com.example.quranplatform.reporting.dto.ResponsibleGroupOverview;
import com.example.quranplatform.reporting.dto.ResponsibleReportDto;
import com.example.quranplatform.reporting.dto.ReviewQueueItem;
import com.example.quranplatform.reporting.dto.StudentReportDto;
import com.example.quranplatform.reporting.dto.TeacherReportDto;
import com.example.quranplatform.reporting.dto.UpcomingSessionItem;
import com.example.quranplatform.reporting.service.ReportingService;
import com.example.quranplatform.session.dto.SessionDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Read-only reporting BFF. Every figure is aggregated from service-owned internal APIs over HTTP;
 * reporting-service owns no business entities and never queries another service's database.
 */
@Service
@RequiredArgsConstructor
public class ReportingServiceImpl implements ReportingService {
    private static final List<String> CORRECTION_STATUSES = List.of("DRAFT", "OPEN", "PRACTICED", "RESOLVED");
    private static final List<String> FOLLOWUP_STATUSES = List.of("OPEN", "ACKNOWLEDGED", "RESOLVED", "DISMISSED");
    private static final List<String> OPEN_FOLLOWUP_STATUSES = List.of("OPEN", "ACKNOWLEDGED");

    private final ClassroomInternalClient classroom;
    private final LearningInternalClient learning;
    private final AccessInternalClient access;
    private final QuranInternalClient quran;
    private final NotificationInternalClient notifications;
    private final AdminInternalClient adminInternalClient;
    private final AppProperties properties;

    // ---- Student ----

    public StudentReportDto studentReport(CurrentUser actor) {
        List<LearningDtos.CorrectionInternal> allCorrections = learning.correctionsByStudent(actor.id()).stream()
                .filter(c -> !"DRAFT".equals(c.status())).toList();
        int open = 0, practiced = 0, resolved = 0;
        for (LearningDtos.CorrectionInternal c : allCorrections) {
            switch (c.status()) {
                case "OPEN" -> open++;
                case "PRACTICED" -> practiced++;
                case "RESOLVED" -> resolved++;
                default -> { }
            }
        }
        List<CorrectionSummary> recent = allCorrections.stream().limit(5)
                .map(c -> new CorrectionSummary(c.id(), c.sessionId(), c.groupId(), c.surahNumber(), c.ayahNumber(),
                        c.status(), c.observation(), c.publishedAt(), c.createdAt()))
                .toList();
        List<StudentAssignmentDto> mine = learning.listForMe(actor);
        int notSubmitted = 0, pendingReview = 0, changes = 0, reviewed = 0, overdue = 0;
        List<PendingAssignment> pending = new ArrayList<>();
        for (StudentAssignmentDto item : mine) {
            String status = item.currentSubmission() == null ? null : item.currentSubmission().status();
            if (status == null) notSubmitted++;
            else if ("SUBMITTED".equals(status) || "REVIEWING".equals(status)) pendingReview++;
            else if ("CHANGES_REQUESTED".equals(status)) changes++;
            else if ("REVIEWED".equals(status)) reviewed++;
            if (item.overdue() && (status == null || "CHANGES_REQUESTED".equals(status))) overdue++;
            boolean needsAction = status == null || "CHANGES_REQUESTED".equals(status);
            if (needsAction && item.open()) {
                pending.add(new PendingAssignment(item.assignment().id(), item.assignment().groupId(), item.assignment().title(),
                        item.assignment().submissionType(), item.assignment().dueAt(), item.overdue(), status, item.attemptCount()));
            }
        }
        AssignmentStats stats = new AssignmentStats(mine.size(), notSubmitted, pendingReview, changes, reviewed, overdue);
        QuranDtos.ReadingPositionSummary readingPos = quran.latestReadingPosition(actor.id());
        ReadingPositionSummary reading = readingPos == null ? null
                : new ReadingPositionSummary(readingPos.editionId(), readingPos.surahNumber(), readingPos.ayahNumber(),
                readingPos.pageNumber(), readingPos.updatedAt());
        List<SessionDto> upcoming = classroom.upcomingFor(actor, 5).stream().map(this::toSessionDto).toList();
        return new StudentReportDto(actor.id(), actor.fullName(), upcoming, open, practiced, resolved, recent, stats,
                pending, reading, Instant.now());
    }

    // ---- Teacher ----

    public TeacherReportDto teacherReport(CurrentUser actor, UUID filterGroupId) {
        List<UUID> groupIds = teacherGroupIds(actor, filterGroupId);
        return buildTeacherReport(actor, groupIds);
    }

    private List<UUID> teacherGroupIds(CurrentUser actor, UUID filterGroupId) {
        if (filterGroupId != null) {
            GroupInfo g = access.findInfo(filterGroupId);
            if (g == null) throw ApiException.notFound("Group");
            if (!(actor.platformAdmin() || access.canTeachGroup(actor, g.id()))) {
                throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Teacher access to this group is required.");
            }
            return List.of(g.id());
        }
        LocalDate today = LocalDate.now();
        return access.accessibleGroupIds(actor, today).stream()
                .filter(gid -> actor.platformAdmin() || access.canTeachGroup(actor, gid))
                .distinct().toList();
    }

    private TeacherReportDto buildTeacherReport(CurrentUser actor, List<UUID> groupIds) {
        Instant now = Instant.now();
        Map<UUID, GroupInfo> groups = new HashMap<>();
        for (UUID gid : groupIds) {
            GroupInfo g = access.findInfo(gid);
            if (g != null) groups.put(gid, g);
        }
        List<UUID> validGroupIds = List.copyOf(groups.keySet());
        List<GroupOverview> overviews = new ArrayList<>();
        List<LearningDtos.CorrectionInternal> allPendingCorrections = learning.correctionsByGroups(validGroupIds,
                List.of("OPEN", "PRACTICED"));
        Set<UUID> studentsWithPending = new LinkedHashSet<>();
        for (LearningDtos.CorrectionInternal c : allPendingCorrections) studentsWithPending.add(c.studentId());
        List<LearningDtos.PendingSubmissionInternal> pendingSubmissions = learning.pendingSubmissions(validGroupIds);
        List<ClassroomDtos.SessionInternal> weekSessions = classroom.sessionsInRange(validGroupIds, now, now.plus(Duration.ofDays(7)));
        List<ClassroomDtos.FollowupInternal> followups = classroom.followupsByGroups(validGroupIds);
        LocalDate today = LocalDate.now();
        for (UUID gid : validGroupIds) {
            GroupInfo g = groups.get(gid);
            int upcoming7 = (int) weekSessions.stream()
                    .filter(s -> s.groupId().equals(gid) && !"CANCELLED".equals(s.status())
                            && !s.scheduledStartAt().isBefore(now)).count();
            int pendingCorr = (int) allPendingCorrections.stream().filter(c -> c.groupId().equals(gid)).count();
            int pendingRev = (int) pendingSubmissions.stream().filter(s -> s.groupId().equals(gid)).count();
            int openFollowups = (int) followups.stream()
                    .filter(f -> f.groupId().equals(gid) && OPEN_FOLLOWUP_STATUSES.contains(f.status())).count();
            overviews.add(new GroupOverview(gid, g.name(), g.status().name(),
                    access.activeStudentIds(gid, today).size(), upcoming7, pendingCorr, pendingRev, openFollowups));
        }
        List<UpcomingSessionItem> upcoming = classroom.upcomingForGroups(validGroupIds, 20).stream()
                .map(s -> toUpcoming(s, groups.get(s.groupId()))).toList();
        List<PendingCorrectionItem> pendingCorrections = allPendingCorrections.stream().limit(10)
                .map(c -> new PendingCorrectionItem(c.id(), c.groupId(), c.studentId(), c.sessionId(),
                        c.surahNumber(), c.ayahNumber(), c.status(), c.createdAt(), c.publishedAt()))
                .toList();
        List<ReviewQueueItem> reviewQueue = pendingSubmissions.stream().limit(10)
                .map(s -> new ReviewQueueItem(s.id(), s.assignmentId(), s.assignmentTitle(), s.groupId(), s.studentId(),
                        s.attemptNumber(), s.status(), s.late(), s.submittedAt()))
                .toList();
        List<ActivityItem> activity = new ArrayList<>();
        for (LearningDtos.CorrectionInternal c : allPendingCorrections.stream().limit(5).toList()) {
            activity.add(new ActivityItem("CORRECTION", c.id(), c.groupId(), "تصحيح تلاوة", c.createdAt()));
        }
        for (LearningDtos.PendingSubmissionInternal s : pendingSubmissions.stream()
                .sorted(Comparator.comparing(LearningDtos.PendingSubmissionInternal::submittedAt).reversed()).limit(5).toList()) {
            activity.add(new ActivityItem("SUBMISSION", s.id(), s.groupId(),
                    s.assignmentTitle() == null ? "تسليم واجب" : s.assignmentTitle(), s.submittedAt()));
        }
        activity.sort(Comparator.comparing(ActivityItem::occurredAt).reversed());
        return new TeacherReportDto(actor.id(), overviews, upcoming, allPendingCorrections.size(), studentsWithPending.size(),
                pendingCorrections, pendingSubmissions.size(), reviewQueue, activity.stream().limit(10).toList(), Instant.now());
    }

    // ---- Responsible ----

    public ResponsibleReportDto responsibleReport(CurrentUser actor, UUID filterGroupId) {
        LocalDate today = LocalDate.now();
        List<UUID> requestedGroupIds;
        if (filterGroupId != null) {
            GroupInfo g = access.findInfo(filterGroupId);
            if (g == null) throw ApiException.notFound("Group");
            if (!(actor.platformAdmin() || access.canCoordinateGroup(actor, g.id()))) {
                throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Coordinator access to this group is required.");
            }
            requestedGroupIds = List.of(g.id());
        } else {
            requestedGroupIds = access.accessibleGroupIds(actor, today).stream()
                    .filter(gid -> actor.platformAdmin() || access.canCoordinateGroup(actor, gid))
                    .distinct().toList();
        }
        Map<UUID, GroupInfo> groups = new HashMap<>();
        for (UUID gid : requestedGroupIds) {
            GroupInfo g = access.findInfo(gid);
            if (g != null) groups.put(gid, g);
        }
        List<UUID> groupIds = List.copyOf(groups.keySet());
        Instant now = Instant.now();
        Instant last14 = now.minus(Duration.ofDays(14));
        Instant last30 = now.minus(Duration.ofDays(30));

        List<PendingAttendanceItem> pendingFinalization = new ArrayList<>();
        int recentSessions = 0;
        int finalizedRecent = 0;
        List<ResponsibleGroupOverview> overviews = new ArrayList<>();
        List<ClassroomDtos.FollowupInternal> allFollowups = classroom.followupsByGroups(groupIds);
        int followupsCreatedInWindow = (int) allFollowups.stream()
                .filter(f -> f.detectedAt() != null && !f.detectedAt().isBefore(last30)).count();

        for (UUID gid : groupIds) {
            GroupInfo g = groups.get(gid);
            List<ClassroomDtos.SessionInternal> next7 = classroom.sessionsInRange(List.of(gid), now, now.plus(Duration.ofDays(7)));
            List<ClassroomDtos.SessionInternal> nextNonCancelled = next7.stream()
                    .filter(s -> !"CANCELLED".equals(s.status())).toList();
            List<ClassroomDtos.SessionInternal> sessionsRecent = classroom.sessionsInRange(List.of(gid), last14, now).stream()
                    .filter(s -> !"CANCELLED".equals(s.status())).toList();
            List<ClassroomDtos.SessionInternal> unfinalized = sessionsRecent.stream()
                    .filter(s -> s.attendanceFinalizedAt() == null).toList();
            for (ClassroomDtos.SessionInternal s : unfinalized.stream()
                    .sorted(Comparator.comparing(ClassroomDtos.SessionInternal::scheduledStartAt).reversed()).toList()) {
                pendingFinalization.add(new PendingAttendanceItem(s.id(), s.groupId(), g.name(),
                        s.topic(), s.scheduledStartAt(), s.scheduledEndAt()));
            }
            recentSessions += sessionsRecent.size();
            finalizedRecent += (int) sessionsRecent.stream().filter(s -> s.attendanceFinalizedAt() != null).count();
            long openFollowups = allFollowups.stream()
                    .filter(f -> f.groupId().equals(gid) && OPEN_FOLLOWUP_STATUSES.contains(f.status())).count();
            overviews.add(new ResponsibleGroupOverview(gid, g.name(), access.activeStudentIds(gid, today).size(),
                    nextNonCancelled.size(),
                    nextNonCancelled.isEmpty() ? null : nextNonCancelled.get(0).scheduledStartAt(),
                    unfinalized.size(), (int) openFollowups));
        }
        pendingFinalization.sort(Comparator.comparing(PendingAttendanceItem::scheduledStartAt).reversed());
        if (pendingFinalization.size() > 20) pendingFinalization = new ArrayList<>(pendingFinalization.subList(0, 20));

        List<UpcomingSessionItem> upcoming = classroom.upcomingForGroups(groupIds, 20).stream()
                .map(s -> toUpcoming(s, groups.get(s.groupId()))).toList();

        Map<String, Integer> attendanceStatusCounts = classroom.attendanceStatusCounts(groupIds, last30, now);
        Map<String, Integer> followupsByStatus = new LinkedHashMap<>();
        for (String st : FOLLOWUP_STATUSES) followupsByStatus.put(st, 0);
        for (ClassroomDtos.FollowupInternal f : allFollowups) followupsByStatus.merge(f.status(), 1, Integer::sum);
        List<FollowupTask> tasks = allFollowups.stream()
                .filter(f -> OPEN_FOLLOWUP_STATUSES.contains(f.status()))
                .sorted(Comparator.comparing(ClassroomDtos.FollowupInternal::detectedAt).reversed())
                .limit(20)
                .map(f -> new FollowupTask(f.id(), f.groupId(),
                        groups.get(f.groupId()) == null ? null : groups.get(f.groupId()).name(),
                        f.studentId(), f.triggerType(), f.status(), f.consecutiveAbsences(), f.rollingAbsences(),
                        f.detectedAt(), f.handledBy(), f.handledAt()))
                .toList();
        List<ExportHistoryItem> exports = classroom.exportsByGroups(groupIds).stream().limit(20)
                .map(e -> new ExportHistoryItem(e.id(), e.sessionId(), e.groupId(), e.format(), e.status(),
                        e.sizeBytes(), e.requestedBy(), e.generatedAt()))
                .toList();
        AttendanceCompletion completion = new AttendanceCompletion(recentSessions, finalizedRecent,
                recentSessions - finalizedRecent, pendingFinalization);
        AbsenceTrends trends = new AbsenceTrends(30, attendanceStatusCounts, followupsCreatedInWindow, followupsByStatus);
        return new ResponsibleReportDto(actor.id(), overviews, upcoming, completion, trends, tasks, exports, Instant.now());
    }

    // ---- Group report ----

    public GroupReportDto groupReport(CurrentUser actor, UUID groupId, LocalDate from, LocalDate to) {
        GroupInfo group = access.findInfo(groupId);
        if (group == null) throw ApiException.notFound("Group");
        boolean allowed = actor.platformAdmin() || access.canTeachGroup(actor, groupId) || access.canCoordinateGroup(actor, groupId);
        if (!allowed) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this group's report.");
        ZoneId zone = ZoneId.of(group.timezone());
        LocalDate toDate = to == null ? LocalDate.now(zone) : to;
        LocalDate fromDate = from == null ? toDate.minusDays(29) : from;
        if (toDate.isBefore(fromDate)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "to must not be before from.");
        if (Duration.between(fromDate.atStartOfDay(), toDate.plusDays(1).atStartOfDay()).toDays() > 366) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "The date range may not exceed 366 days.");
        }
        Instant fromInstant = fromDate.atStartOfDay(zone).toInstant();
        Instant toInstant = toDate.plusDays(1).atStartOfDay(zone).toInstant();
        List<ClassroomDtos.SessionInternal> sessions = classroom.sessionsInRange(List.of(groupId), fromInstant, toInstant);
        Instant now = Instant.now();
        int cancelled = 0, completed = 0, live = 0, published = 0, planned = 0, upcoming = 0, finalized = 0;
        for (ClassroomDtos.SessionInternal s : sessions) {
            if (s.attendanceFinalizedAt() != null) finalized++;
            if (s.scheduledStartAt().isAfter(now) && !"CANCELLED".equals(s.status())) upcoming++;
            switch (s.status()) {
                case "CANCELLED" -> cancelled++;
                case "COMPLETED" -> completed++;
                case "LIVE" -> live++;
                case "PUBLISHED" -> published++;
                case "PLANNED" -> planned++;
                default -> { }
            }
        }
        GroupSessionStats stats = new GroupSessionStats(sessions.size(), cancelled, completed, live, published, planned, upcoming, finalized);
        var attendance = classroom.groupAttendance(actor, groupId, fromDate, toDate);
        Map<String, Integer> correctionsByStatus = new LinkedHashMap<>();
        for (String st : CORRECTION_STATUSES) correctionsByStatus.put(st, 0);
        for (LearningDtos.CorrectionInternal c : learning.correctionsByGroups(List.of(groupId), List.of())) {
            if (c.createdAt() != null && (c.createdAt().isBefore(fromInstant) || c.createdAt().isAfter(toInstant))) continue;
            correctionsByStatus.merge(c.status(), 1, Integer::sum);
        }
        int pendingReviews = learning.pendingSubmissions(List.of(groupId)).size();
        int activeAssignments = learning.activeAssignmentCount(groupId);
        Map<String, Integer> followupsByStatus = new LinkedHashMap<>();
        for (String st : FOLLOWUP_STATUSES) followupsByStatus.put(st, 0);
        for (ClassroomDtos.FollowupInternal f : classroom.followupsByGroups(List.of(groupId))) {
            followupsByStatus.merge(f.status(), 1, Integer::sum);
        }
        int exportCount = classroom.exportsByGroups(List.of(groupId)).size();
        return new GroupReportDto(groupId, group.name(), fromDate, toDate, stats, attendance, correctionsByStatus,
                pendingReviews, activeAssignments, followupsByStatus, exportCount, Instant.now());
    }

    // ---- Admin ----

    public AdminReportDto adminReport(CurrentUser actor) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        AccessDtos.UserStats userStats = access.userStats();
        AccessDtos.GroupStats groupStats = access.groupStats();
        ClassroomDtos.SessionStats sessionStats = classroom.sessionStats();
        LearningDtos.LearningStats learningStats = learning.stats();
        NotificationDtos.NotificationStats notificationStats = notifications.stats();
        Map<String, Long> outbox = adminInternalClient.outboxSummary();

        AdminIntegrationsDto integrations = new AdminIntegrationsDto(
                properties.getIntegrations().isEmailEnabled(),
                properties.getIntegrations().isWhatsappEnabled(),
                properties.getKeycloak().isAdminEnabled(),
                properties.getStorage().getType());

        QuranDtos.EditionStats editionStats = quran.editionStats();
        List<AdminDatasetSummaryDto> datasets = new ArrayList<>();
        if (editionStats.recentDatasets() != null) {
            for (QuranDtos.DatasetSummary d : editionStats.recentDatasets()) {
                datasets.add(new AdminDatasetSummaryDto(d.id(), d.editionId(), d.versionLabel(), d.status(),
                        d.synthetic(), d.totalAyahs(), d.importedAt(), d.publishedAt()));
            }
        }
        AdminQuranDto quranSummary = new AdminQuranDto(editionStats.editionsTotal(),
                editionStats.editionsPublished(), datasets);
        return new AdminReportDto(actor.id(), userStats.total(), userStats.active(), userStats.inactive(),
                groupStats.total(), groupStats.active(), groupStats.archived(),
                sessionStats.total(), sessionStats.cancelled(), sessionStats.completed(),
                learningStats.availableResources(), learningStats.coursesTotal(),
                outbox, notificationStats.deliveryAttemptsByStatus(), notificationStats.notificationsTotal(),
                properties.getJobs().isEnabled(), properties.getStorage().getType(), integrations, quranSummary);
    }

    private UpcomingSessionItem toUpcoming(ClassroomDtos.SessionInternal s, GroupInfo group) {
        return new UpcomingSessionItem(s.id(), s.groupId(), group == null ? null : group.name(), s.topic(),
                s.scheduledStartAt(), s.scheduledEndAt(), s.timezone(), s.status(), s.summaryPresent(),
                s.attendanceFinalizedAt() != null);
    }

    private SessionDto toSessionDto(ClassroomDtos.SessionInternal s) {
        return new SessionDto(s.id(), s.groupId(), s.scheduleId(), s.scheduledStartAt(), s.scheduledEndAt(),
                s.timezone(), s.topic(), s.objectives(), s.meetUrl(), s.meetSpaceResourceName(), s.status(),
                s.publishedAt(), s.cancelledAt(), s.cancellationReason(), s.createdBy(), s.verseActivityEnabled(),
                s.verseActivityDeadline(), s.attendanceFinalizedAt(), s.attendanceFinalizedBy(), s.createdAt(), s.updatedAt());
    }
}
