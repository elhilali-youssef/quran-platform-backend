package com.example.quranplatform.classroom.client;

import com.example.quranplatform.attendance.dto.GroupAttendanceDto;
import com.example.quranplatform.common.api.ActorRef;
import com.example.quranplatform.common.client.InternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.security.CurrentUser;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** HTTP client for classroom-service internal APIs (sessions, attendance, verse activities). */
@Component
public class ClassroomInternalClient {
    private final InternalClient http;
    private final AppProperties properties;

    public ClassroomInternalClient(InternalClient http, AppProperties properties) {
        this.http = http;
        this.properties = properties;
    }

    private String base() { return properties.getClients().getClassroomUrl(); }

    public ClassroomDtos.SessionInternal requireSession(UUID sessionId) {
        return http.get(base(), "/internal/v1/sessions/" + sessionId, ClassroomDtos.SessionInternal.class);
    }

    public ClassroomDtos.SessionInternal requireVisibleSession(CurrentUser actor, UUID sessionId) {
        ActorRef ref = ActorRef.from(actor);
        return http.post(base(), "/internal/v1/sessions/" + sessionId + "/visible", ref,
                ClassroomDtos.SessionInternal.class);
    }

    public void markAttendanceFinalized(UUID sessionId, UUID actorId) {
        http.post(base(), "/internal/v1/sessions/" + sessionId + "/attendance-finalized?actorId=" + actorId, Map.of(), Void.class);
    }

    public List<ClassroomDtos.SessionInternal> upcomingFor(CurrentUser actor, int limit) {
        ClassroomDtos.SessionInternal[] arr = http.post(base(), "/internal/v1/sessions/upcoming-for?limit=" + limit,
                ActorRef.from(actor), ClassroomDtos.SessionInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public List<ClassroomDtos.SessionInternal> upcomingForGroups(List<UUID> groupIds, int limit) {
        if (groupIds == null || groupIds.isEmpty()) return List.of();
        ClassroomDtos.SessionInternal[] arr = http.post(base(), "/internal/v1/sessions/upcoming-groups",
                new ClassroomDtos.UpcomingQuery(groupIds, limit), ClassroomDtos.SessionInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public List<ClassroomDtos.SessionInternal> sessionsInRange(List<UUID> groupIds, Instant from, Instant to) {
        if (groupIds == null || groupIds.isEmpty()) return List.of();
        ClassroomDtos.SessionInternal[] arr = http.post(base(), "/internal/v1/sessions/range",
                new ClassroomDtos.RangeQuery(groupIds, from, to), ClassroomDtos.SessionInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public List<ClassroomDtos.SessionInternal> dueReminders(Instant from, Instant to) {
        ClassroomDtos.SessionInternal[] arr = http.get(base(),
                "/internal/v1/sessions/due-reminders?from=" + from + "&to=" + to, ClassroomDtos.SessionInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public List<ClassroomDtos.SessionInternal> dueVerseDeadlines(Instant from, Instant to) {
        ClassroomDtos.SessionInternal[] arr = http.get(base(),
                "/internal/v1/sessions/due-verse-deadlines?from=" + from + "&to=" + to, ClassroomDtos.SessionInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public Set<UUID> verseActivityStudentIds(UUID sessionId) {
        UUID[] arr = http.get(base(), "/internal/v1/verse-activities/session/" + sessionId + "/student-ids", UUID[].class);
        return arr == null ? Set.of() : Set.of(arr);
    }

    public List<ClassroomDtos.FollowupInternal> followupsByGroups(List<UUID> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) return List.of();
        ClassroomDtos.FollowupInternal[] arr = http.post(base(), "/internal/v1/attendance/followups/by-groups",
                groupIds, ClassroomDtos.FollowupInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public Map<String, Integer> attendanceStatusCounts(List<UUID> groupIds, Instant from, Instant to) {
        if (groupIds == null || groupIds.isEmpty()) return Map.of();
        ClassroomDtos.AttendanceStatusCounts resp = http.post(base(), "/internal/v1/attendance/status-counts",
                new ClassroomDtos.RangeQuery(groupIds, from, to), ClassroomDtos.AttendanceStatusCounts.class);
        return resp == null || resp.counts() == null ? Map.of() : resp.counts();
    }

    public List<ClassroomDtos.ExportInternal> exportsByGroups(List<UUID> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) return List.of();
        ClassroomDtos.ExportInternal[] arr = http.post(base(), "/internal/v1/attendance/exports/by-groups",
                groupIds, ClassroomDtos.ExportInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public ClassroomDtos.SessionStats sessionStats() {
        return http.get(base(), "/internal/v1/stats/sessions", ClassroomDtos.SessionStats.class);
    }

    public GroupAttendanceDto groupAttendance(CurrentUser actor, UUID groupId, LocalDate from, LocalDate to) {
        return http.post(base(), "/internal/v1/attendance/group-summary?groupId=" + groupId + "&from=" + from + "&to=" + to,
                ActorRef.from(actor), GroupAttendanceDto.class);
    }
}
